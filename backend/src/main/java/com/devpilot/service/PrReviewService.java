package com.devpilot.service;

import com.devpilot.domain.PrReview;
import com.devpilot.domain.PrReviewComment;
import com.devpilot.domain.PullRequest;
import com.devpilot.domain.RepoBranch;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.repository.PrReviewCommentRepository;
import com.devpilot.repository.PrReviewRepository;
import com.devpilot.repository.RepoBranchRepository;
import com.devpilot.security.TokenEncryptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrReviewService {

    private final PrReviewRepository prReviewRepository;
    private final PrReviewCommentRepository prReviewCommentRepository;
    private final RepoBranchRepository repoBranchRepository;
    private final GitHubClientService gitHubClientService;
    private final CodeSearchService codeSearchService;
    private final AiClientService aiClientService;
    private final TokenEncryptionService tokenEncryptionService;

    @Async
    public void runPrReview(UUID reviewId) {
        PrReview review = prReviewRepository.findByIdWithGraph(reviewId).orElseThrow();
        PullRequest pr = review.getPullRequest();
        RepositoryEntity repo = pr.getRepository();

        try {
            review.setStatus("RUNNING");
            prReviewRepository.save(review);

            String accessToken = tokenEncryptionService.decrypt(repo.getUser().getEncryptedAccessToken());
            String diff = gitHubClientService.getPullRequestDiff(
                    accessToken, repo.getOwner(), repo.getName(), pr.getPrNumber()
            );

            String contextBlock = "";
            RepoBranch targetBranch = repoBranchRepository
                    .findByRepositoryIdAndBranchName(repo.getId(), pr.getTargetBranch())
                    .orElse(null);

            if (targetBranch != null && aiClientService.isConfigured() && diff != null && !diff.isBlank()) {
                String querySnippet = diff.length() > 1500 ? diff.substring(0, 1500) : diff;
                float[] queryVec = aiClientService.createEmbedding(pr.getTitle() + "\n" + querySnippet);
                List<CodeSearchService.RetrievedChunk> related = codeSearchService.hybridSearch(
                        repo.getId(), targetBranch.getId(), pr.getTitle(), queryVec, 5
                );
                contextBlock = related.stream()
                        .map(c -> "--- " + c.filePath() + " (L" + c.startLine() + "-" + c.endLine() + ") ---\n" + c.content())
                        .collect(Collectors.joining("\n\n"));
            }

            String systemPrompt = """
                    You are a senior software engineer performing a focused GitHub Pull Request review.
                    Analyze the PR diff against the existing codebase context.
                    Highlight bugs, security risks, edge cases, and architectural issues concisely.
                    """;

            String userPrompt = "PR #" + pr.getPrNumber() + ": " + pr.getTitle() + "\n"
                    + "Branches: " + pr.getSourceBranch() + " -> " + pr.getTargetBranch() + "\n\n"
                    + (contextBlock.isEmpty() ? "" : "Relevant Codebase Context:\n" + contextBlock + "\n\n")
                    + "Diff:\n" + (diff != null && diff.length() > 12000 ? diff.substring(0, 12000) : diff);

            String summary = aiClientService.isConfigured()
                    ? aiClientService.completeChat(systemPrompt, userPrompt)
                    : "AI_API_KEY is not configured. Configure it in .env to run automated PR reviews.";

            review.setSummary(summary);
            review.setRiskLevel("MEDIUM");
            review.setStatus("COMPLETED");
            review.setCompletedAt(Instant.now());
            prReviewRepository.save(review);

            prReviewCommentRepository.save(PrReviewComment.builder()
                    .review(review)
                    .filePath("SUMMARY")
                    .severity("INFO")
                    .category("ARCHITECTURE")
                    .commentBody(summary)
                    .build());
        } catch (Exception ex) {
            log.error("PR review failed for {}", reviewId, ex);
            review.setStatus("FAILED");
            review.setSummary("Review failed: " + ex.getMessage());
            review.setCompletedAt(Instant.now());
            prReviewRepository.save(review);
        }
    }
}
