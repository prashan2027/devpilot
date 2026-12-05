package com.devpilot.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "repo_files")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepoFile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private RepoBranch branch;

    @Column(name = "file_path", nullable = false)
    private String filePath;

    @Column(name = "blob_sha", nullable = false)
    private String blobSha;

    private String language;

    @Column(name = "line_count", nullable = false)
    private int lineCount;

    @Column(name = "byte_size", nullable = false)
    private int byteSize;

    @Column(name = "is_ignored", nullable = false)
    private boolean isIgnored;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = Instant.now();
    }
}
