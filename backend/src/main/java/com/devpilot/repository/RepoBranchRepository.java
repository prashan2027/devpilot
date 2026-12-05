package com.devpilot.repository;

import com.devpilot.domain.RepoBranch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepoBranchRepository extends JpaRepository<RepoBranch, UUID> {
    List<RepoBranch> findByRepositoryIdOrderByBranchNameAsc(UUID repositoryId);
    Optional<RepoBranch> findByRepositoryIdAndBranchName(UUID repositoryId, String branchName);
}
