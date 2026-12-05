package com.devpilot.repository;

import com.devpilot.domain.PrReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PrReviewRepository extends JpaRepository<PrReview, UUID> {
    List<PrReview> findByPullRequestIdOrderByCreatedAtDesc(UUID pullRequestId);

    @Query("""
            SELECT r FROM PrReview r
            JOIN FETCH r.pullRequest pr
            JOIN FETCH pr.repository repo
            JOIN FETCH repo.user u
            WHERE r.id = :id
            """)
    Optional<PrReview> findByIdWithGraph(@Param("id") UUID id);
}
