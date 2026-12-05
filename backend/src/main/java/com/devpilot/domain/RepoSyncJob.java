package com.devpilot.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "repo_sync_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepoSyncJob {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private RepoBranch branch;

    @Column(name = "trigger_type", nullable = false)
    private String triggerType;

    @Column(name = "target_commit_sha")
    private String targetCommitSha;

    @Column(nullable = false)
    private String status;

    @Column(name = "files_total", nullable = false)
    private int filesTotal;

    @Column(name = "files_processed", nullable = false)
    private int filesProcessed;

    @Column(name = "chunks_created", nullable = false)
    private int chunksCreated;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        if (this.triggerType == null) this.triggerType = "MANUAL";
        if (this.status == null) this.status = "QUEUED";
    }
}
