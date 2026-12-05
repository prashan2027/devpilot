package com.devpilot.repository;

import com.devpilot.domain.RepoFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepoFileRepository extends JpaRepository<RepoFile, UUID> {
    List<RepoFile> findByBranchId(UUID branchId);
    Optional<RepoFile> findByBranchIdAndFilePath(UUID branchId, String filePath);
}
