package com.devpilot.controller;

import com.devpilot.domain.PrReview;
import com.devpilot.domain.PullRequest;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.domain.User;
import com.devpilot.repository.PrReviewRepository;
import com.devpilot.repository.PullRequestRepository;
import com.devpilot.repository.RepositoryEntityRepository;
import com.devpilot.repository.UserRepository;
import com.devpilot.security.TokenEncryptionService;
import com.devpilot.service.GitHubClientService;
import com.devpilot.service.PrReviewService;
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
@RequestMapping("/api/repos/{repoId}/pulls")
@RequiredArgsConstructor
public class PullRequestController {

    private final UserRepository userRepository;
    private final RepositoryEntityRepository repositoryEntityRepository;
    private final PullRequestRepository pullRequestRepository;
    private final PrReviewRepository prReviewRepository;
    private final PrReviewService prReviewService;
    private final GitHubClientService gitHubClientService;
    private final TokenEncryptionService tokenEncryptionService;

    @GetMapping
    public List<PullRequest> listPullRequests(@PathVariable UUID repoId, Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        RepositoryEntity repo = repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        syncPullRequestsFromGitHub(userId, repo);
        return pullRequestRepository.findByRepositoryIdOrderByPrNumberDesc(repoId);
    }

    @GetMapping("/{prNumber}/reviews")
    public List<PrReview> listPrReviews(
            @PathVariable UUID repoId,
            @PathVariable int prNumber,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        PullRequest pr = pullRequestRepository.findByRepositoryIdAndPrNumber(repoId, prNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pull request not found"));
        return prReviewRepository.findByPullRequestIdOrderByCreatedAtDesc(pr.getId());
    }

    @PostMapping("/{prNumber}/review")
    public Map<String, Object> triggerAiReview(
            @PathVariable UUID repoId,
            @PathVariable int prNumber,
            Authentication authentication
    ) {
        UUID userId = (UUID) authentication.getPrincipal();
        repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));

        PullRequest pr = pullRequestRepository.findByRepositoryIdAndPrNumber(repoId, prNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pull request not found"));

        PrReview review = prReviewRepository.save(PrReview.builder()
                .pullRequest(pr)
                .reviewedCommitSha(pr.getHeadSha())
                .status("PENDING")
                .build());

        prReviewService.runPrReview(review.getId());

        return Map.of(
                "reviewId", review.getId(),
                "prNumber", pr.getPrNumber(),
                "status", review.getStatus()
        );
    }

    @SuppressWarnings("unchecked")
    private void syncPullRequestsFromGitHub(UUID userId, RepositoryEntity repo) {
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) return;
            String token = tokenEncryptionService.decrypt(user.getEncryptedAccessToken());
            List<Map<String, Object>> ghPrs = gitHubClientService.listPullRequests(token, repo.getOwner(), repo.getName());
            if (ghPrs == null) return;

            for (Map<String, Object> ghPr : ghPrs) {
                int prNumber = ((Number) ghPr.get("number")).intValue();
                Map<String, Object> prUser = (Map<String, Object>) ghPr.get("user");
                Map<String, Object> head = (Map<String, Object>) ghPr.get("head");
                Map<String, Object> base = (Map<String, Object>) ghPr.get("base");

                PullRequest entity = pullRequestRepository.findByRepositoryIdAndPrNumber(repo.getId(), prNumber)
                        .orElseGet(PullRequest::new);
                entity.setRepository(repo);
                entity.setPrNumber(prNumber);
                entity.setTitle(String.valueOf(ghPr.getOrDefault("title", "")));
                entity.setAuthorUsername(prUser != null ? String.valueOf(prUser.getOrDefault("login", "unknown")) : "unknown");
                entity.setSourceBranch(head != null ? String.valueOf(head.getOrDefault("ref", "")) : "");
                entity.setHeadSha(head != null ? String.valueOf(head.getOrDefault("sha", "")) : "");
                entity.setTargetBranch(base != null ? String.valueOf(base.getOrDefault("ref", "")) : "");
                entity.setBaseSha(base != null ? String.valueOf(base.getOrDefault("sha", "")) : "");
                entity.setState(String.valueOf(ghPr.getOrDefault("state", "open")).toUpperCase());
                entity.setHtmlUrl(String.valueOf(ghPr.getOrDefault("html_url", "")));
                pullRequestRepository.save(entity);
            }
        } catch (Exception ex) {
            log.warn("Failed to sync pull requests from GitHub for {}", repo.getFullName(), ex);
        }
    }
}
