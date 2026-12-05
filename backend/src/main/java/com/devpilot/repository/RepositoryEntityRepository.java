package com.devpilot.repository;

import com.devpilot.domain.RepositoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepositoryEntityRepository extends JpaRepository<RepositoryEntity, UUID> {
    List<RepositoryEntity> findByUserIdOrderByUpdatedAtDesc(UUID userId);
    Optional<RepositoryEntity> findByIdAndUserId(UUID id, UUID userId);
    Optional<RepositoryEntity> findByUserIdAndGithubRepoId(UUID userId, Long githubRepoId);
}
