package com.devpilot.service;

import com.devpilot.domain.RepoBranch;
import com.devpilot.domain.RepoFile;
import com.devpilot.domain.RepoSyncJob;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.repository.RepoBranchRepository;
import com.devpilot.repository.RepoFileRepository;
import com.devpilot.repository.RepoSyncJobRepository;
import com.devpilot.security.TokenEncryptionService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepoSyncService {

    private final RepoBranchRepository repoBranchRepository;
    private final RepoSyncJobRepository repoSyncJobRepository;
    private final RepoFileRepository repoFileRepository;
    private final GitHubClientService gitHubClientService;
    private final CodeChunkingService codeChunkingService;
    private final CodeSearchService codeSearchService;
    private final AiClientService aiClientService;
    private final TokenEncryptionService tokenEncryptionService;

    @Async
    public void runBranchSync(UUID jobId) {
        RepoSyncJob job = repoSyncJobRepository.findByIdWithGraph(jobId).orElseThrow();
        RepoBranch branch = job.getBranch();
        RepositoryEntity repo = branch.getRepository();

        try {
            job.setStatus("RUNNING");
            job.setStartedAt(Instant.now());
            repoSyncJobRepository.save(job);

            String accessToken = tokenEncryptionService.decrypt(repo.getUser().getEncryptedAccessToken());
            JsonNode branchNode = gitHubClientService.getBranch(
                    accessToken, repo.getOwner(), repo.getName(), branch.getBranchName()
            );
            String headSha = branchNode.path("commit").path("sha").asText();
            job.setTargetCommitSha(headSha);

            JsonNode treeNode = gitHubClientService.getRecursiveTree(
                    accessToken, repo.getOwner(), repo.getName(), headSha
            );
            JsonNode entries = treeNode.path("tree");

            Map<String, RepoFile> existingFiles = new HashMap<>();
            for (RepoFile file : repoFileRepository.findByBranchId(branch.getId())) {
                existingFiles.put(file.getFilePath(), file);
            }

            int totalFiles = 0;
            int processedFiles = 0;
            int chunksCreated = 0;

            for (JsonNode entry : entries) {
                if ("blob".equals(entry.path("type").asText())) {
                    totalFiles++;
                }
            }
            job.setFilesTotal(totalFiles);
            repoSyncJobRepository.save(job);

            for (JsonNode entry : entries) {
                if (!"blob".equals(entry.path("type").asText())) {
                    continue;
                }
                String path = entry.path("path").asText();
                String blobSha = entry.path("sha").asText();
                int size = entry.path("size").asInt(0);

                if (codeChunkingService.shouldIgnore(path, size)) {
                    processedFiles++;
                    continue;
                }

                RepoFile existing = existingFiles.get(path);
                if (existing != null && blobSha.equals(existing.getBlobSha())) {
                    processedFiles++;
                    continue;
                }

                String content = gitHubClientService.getBlobContent(
                        accessToken, repo.getOwner(), repo.getName(), blobSha
                );
                List<CodeChunkingService.CodeChunkSlice> slices = codeChunkingService.chunkFile(path, content);

                RepoFile savedFile = existing != null ? existing : new RepoFile();
                savedFile.setBranch(branch);
                savedFile.setFilePath(path);
                savedFile.setBlobSha(blobSha);
                savedFile.setLanguage(codeChunkingService.detectLanguage(path));
                savedFile.setLineCount(content.split("\r?\n", -1).length);
                savedFile.setByteSize(size);
                savedFile.setIgnored(false);
                savedFile = repoFileRepository.save(savedFile);

                codeSearchService.deleteChunksForFile(savedFile.getId());

                if (aiClientService.isConfigured()) {
                    for (CodeChunkingService.CodeChunkSlice slice : slices) {
                        String embedInput = path + " (L" + slice.startLine() + "-" + slice.endLine() + ")\n" + slice.content();
                        float[] embedding = aiClientService.createEmbedding(embedInput);
                        codeSearchService.insertChunk(
                                repo.getId(),
                                branch.getId(),
                                savedFile.getId(),
                                slice.chunkIndex(),
                                slice.startLine(),
                                slice.endLine(),
                                slice.content(),
                                slice.tokenEstimate(),
                                embedding,
                                headSha
                        );
                        chunksCreated++;
                    }
                }

                processedFiles++;
                if (processedFiles % 10 == 0) {
                    job.setFilesProcessed(processedFiles);
                    job.setChunksCreated(chunksCreated);
                    repoSyncJobRepository.save(job);
                }
            }

            branch.setHeadSha(headSha);
            branch.setSyncStatus("READY");
            branch.setTotalFiles(processedFiles);
            branch.setTotalChunks(codeSearchService.countChunksForBranch(branch.getId()));
            branch.setLastSyncedAt(Instant.now());
            repoBranchRepository.save(branch);

            job.setStatus("COMPLETED");
            job.setFilesProcessed(processedFiles);
            job.setChunksCreated(chunksCreated);
            job.setCompletedAt(Instant.now());
            repoSyncJobRepository.save(job);
        } catch (Exception ex) {
            log.error("Branch sync failed for job {}", jobId, ex);
            branch.setSyncStatus("FAILED");
            repoBranchRepository.save(branch);

            job.setStatus("FAILED");
            job.setErrorMessage(ex.getMessage());
            job.setCompletedAt(Instant.now());
            repoSyncJobRepository.save(job);
        }
    }
}
