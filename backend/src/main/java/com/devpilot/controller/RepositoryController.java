package com.devpilot.controller;

import com.devpilot.domain.RepoBranch;
import com.devpilot.domain.RepoSyncJob;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.domain.User;
import com.devpilot.repository.RepoBranchRepository;
import com.devpilot.repository.RepoSyncJobRepository;
import com.devpilot.repository.RepositoryEntityRepository;
import com.devpilot.repository.UserRepository;
import com.devpilot.security.TokenEncryptionService;
import com.devpilot.service.GitHubClientService;
import com.devpilot.service.RepoSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/repos")
@RequiredArgsConstructor
public class RepositoryController {

    private final UserRepository userRepository;
    private final RepositoryEntityRepository repositoryEntityRepository;
    private final RepoBranchRepository repoBranchRepository;
    private final RepoSyncJobRepository repoSyncJobRepository;
    private final GitHubClientService gitHubClientService;
    private final RepoSyncService repoSyncService;
    private final TokenEncryptionService tokenEncryptionService;

    @GetMapping
    public List<RepositoryEntity> listRepositories(Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        return repositoryEntityRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    @GetMapping("/github")
    public List<Map<String, Object>> listGitHubRepositories(Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        String token = tokenEncryptionService.decrypt(user.getEncryptedAccessToken());
        return gitHubClientService.listUserRepositories(token);
    }

    @PostMapping("/connect")
    public RepositoryEntity connectRepository(
            @RequestBody Map<String, Object> payload,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        Long githubRepoId = ((Number) payload.get("githubRepoId")).longValue();
        String owner = String.valueOf(payload.get("owner"));
        String name = String.valueOf(payload.get("name"));
        String fullName = String.valueOf(payload.get("fullName"));
        String defaultBranch = String.valueOf(payload.getOrDefault("defaultBranch", "main"));
        String htmlUrl = String.valueOf(payload.get("htmlUrl"));
        boolean isPrivate = Boolean.TRUE.equals(payload.get("isPrivate"));

        RepositoryEntity repo = repositoryEntityRepository.findByUserIdAndGithubRepoId(userId, githubRepoId)
                .orElseGet(() -> repositoryEntityRepository.save(RepositoryEntity.builder()
                        .user(user)
                        .githubRepoId(githubRepoId)
                        .owner(owner)
                        .name(name)
                        .fullName(fullName)
                        .defaultBranch(defaultBranch)
                        .htmlUrl(htmlUrl)
                        .isPrivate(isPrivate)
                        .build()));

        repoBranchRepository.findByRepositoryIdAndBranchName(repo.getId(), defaultBranch)
                .orElseGet(() -> repoBranchRepository.save(RepoBranch.builder()
                        .repository(repo)
                        .branchName(defaultBranch)
                        .syncStatus("PENDING")
                        .build()));

        syncBranchesFromGitHub(user, repo);
        return repo;
    }

    @GetMapping("/{repoId}/branches")
    public List<RepoBranch> listBranches(@PathVariable UUID repoId, Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        RepositoryEntity repo = repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        List<RepoBranch> existing = repoBranchRepository.findByRepositoryIdOrderByBranchNameAsc(repoId);
        if (existing.size() <= 1) {
            userRepository.findById(userId).ifPresent(user -> syncBranchesFromGitHub(user, repo));
            existing = repoBranchRepository.findByRepositoryIdOrderByBranchNameAsc(repoId);
        }
        return existing;
    }

    private void syncBranchesFromGitHub(User user, RepositoryEntity repo) {
        try {
            String token = tokenEncryptionService.decrypt(user.getEncryptedAccessToken());
            List<Map<String, Object>> ghBranches = gitHubClientService.listBranches(token, repo.getOwner(), repo.getName());
            if (ghBranches == null) return;
            for (Map<String, Object> ghBranch : ghBranches) {
                Object nameObj = ghBranch.get("name");
                if (nameObj == null) continue;
                String branchName = String.valueOf(nameObj);
                repoBranchRepository.findByRepositoryIdAndBranchName(repo.getId(), branchName)
                        .orElseGet(() -> repoBranchRepository.save(RepoBranch.builder()
                                .repository(repo)
                                .branchName(branchName)
                                .syncStatus("PENDING")
                                .build()));
            }
        } catch (Exception ex) {
            log.warn("Failed to sync branches from GitHub for {}", repo.getFullName(), ex);
        }
    }

    @PostMapping("/{repoId}/branches/{branchName}/sync")
    public Map<String, Object> triggerBranchSync(
            @PathVariable UUID repoId,
            @PathVariable String branchName,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        RepositoryEntity repo = repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        RepoBranch branch = repoBranchRepository.findByRepositoryIdAndBranchName(repoId, branchName)
                .orElseGet(() -> repoBranchRepository.save(RepoBranch.builder()
                        .repository(repo)
                        .branchName(branchName)
                        .syncStatus("PENDING")
                        .build()));

        branch.setSyncStatus("SYNCING");
        repoBranchRepository.save(branch);

        RepoSyncJob job = repoSyncJobRepository.save(RepoSyncJob.builder()
                .branch(branch)
                .triggerType("MANUAL")
                .status("QUEUED")
                .build());

        repoSyncService.runBranchSync(job.getId());

        return Map.of(
                "jobId", job.getId(),
                "branchId", branch.getId(),
                "branchName", branch.getBranchName(),
                "status", job.getStatus()
        );
    }

    @GetMapping("/{repoId}/sync-jobs/{jobId}")
    public RepoSyncJob getSyncJob(
            @PathVariable UUID repoId,
            @PathVariable UUID jobId,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));
        return repoSyncJobRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sync job not found"));
    }
}
