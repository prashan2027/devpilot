package com.devpilot.controller;

import com.devpilot.domain.PrReview;
import com.devpilot.domain.PullRequest;
import com.devpilot.domain.RepositoryEntity;
import com.devpilot.repository.PrReviewRepository;
import com.devpilot.repository.PullRequestRepository;
import com.devpilot.repository.RepositoryEntityRepository;
import com.devpilot.service.PrReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/repos/{repoId}/pulls")
@RequiredArgsConstructor
public class PullRequestController {

    private final RepositoryEntityRepository repositoryEntityRepository;
    private final PullRequestRepository pullRequestRepository;
    private final PrReviewRepository prReviewRepository;
    private final PrReviewService prReviewService;

    @GetMapping
    public List<PullRequest> listPullRequests(@PathVariable UUID repoId, Authentication authentication) {
        UUID userId = (UUID) authentication.getPrincipal();
        repositoryEntityRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Repository not found"));
        return pullRequestRepository.findByRepositoryIdOrderByPrNumberDesc(repoId);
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
}
