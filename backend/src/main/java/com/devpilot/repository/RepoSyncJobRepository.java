package com.devpilot.repository;

import com.devpilot.domain.RepoSyncJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepoSyncJobRepository extends JpaRepository<RepoSyncJob, UUID> {
    List<RepoSyncJob> findTop10ByBranchIdOrderByCreatedAtDesc(UUID branchId);

    @Query("""
            SELECT j FROM RepoSyncJob j
            JOIN FETCH j.branch b
            JOIN FETCH b.repository r
            JOIN FETCH r.user u
            WHERE j.id = :id
            """)
    Optional<RepoSyncJob> findByIdWithGraph(@Param("id") UUID id);
}
