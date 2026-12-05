package com.devpilot.repository;

import com.devpilot.domain.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatSessionRepository extends JpaRepository<ChatSession, UUID> {
    List<ChatSession> findByUserIdAndRepositoryIdOrderByUpdatedAtDesc(UUID userId, UUID repositoryId);
}
