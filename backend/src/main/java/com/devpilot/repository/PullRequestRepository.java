package com.devpilot.repository;

import com.devpilot.domain.PullRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PullRequestRepository extends JpaRepository<PullRequest, UUID> {
    List<PullRequest> findByRepositoryIdOrderByPrNumberDesc(UUID repositoryId);
    Optional<PullRequest> findByRepositoryIdAndPrNumber(UUID repositoryId, int prNumber);
}
