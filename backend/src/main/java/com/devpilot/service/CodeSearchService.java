package com.devpilot.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CodeSearchService {

    private final JdbcTemplate jdbcTemplate;

    public record RetrievedChunk(
            UUID chunkId,
            String filePath,
            int startLine,
            int endLine,
            String commitSha,
            String content,
            double score
    ) {}

    public void deleteChunksForFile(UUID fileId) {
        jdbcTemplate.update("DELETE FROM code_chunks WHERE file_id = ?", fileId);
    }

    public int countChunksForBranch(UUID branchId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM code_chunks WHERE branch_id = ?",
                Integer.class,
                branchId
        );
        return count != null ? count : 0;
    }

    public void insertChunk(
            UUID repoId,
            UUID branchId,
            UUID fileId,
            int chunkIndex,
            int startLine,
            int endLine,
            String content,
            int tokenCount,
            float[] embedding,
            String commitSha
    ) {
        String vectorLiteral = toVectorLiteral(embedding);
        jdbcTemplate.update("""
                INSERT INTO code_chunks (
                    repo_id, branch_id, file_id, chunk_index,
                    start_line, end_line, content, token_count, embedding, commit_sha
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS vector), ?)
                """,
                repoId, branchId, fileId, chunkIndex,
                startLine, endLine, content, tokenCount, vectorLiteral, commitSha
        );
    }

    public List<RetrievedChunk> hybridSearch(UUID repoId, UUID branchId, String queryText, float[] queryEmbedding, int topK) {
        String vectorLiteral = toVectorLiteral(queryEmbedding);
        return jdbcTemplate.query("""
                SELECT
                    c.id AS chunk_id,
                    f.file_path,
                    c.start_line,
                    c.end_line,
                    c.commit_sha,
                    c.content,
                    (1 - (c.embedding <=> CAST(? AS vector))) * 0.8 +
                    COALESCE(ts_rank(c.search_tsv, plainto_tsquery('english', ?)), 0) * 0.2 AS score
                FROM code_chunks c
                JOIN repo_files f ON f.id = c.file_id
                WHERE c.repo_id = ? AND c.branch_id = ? AND c.embedding IS NOT NULL
                ORDER BY score DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new RetrievedChunk(
                        UUID.fromString(rs.getString("chunk_id")),
                        rs.getString("file_path"),
                        rs.getInt("start_line"),
                        rs.getInt("end_line"),
                        rs.getString("commit_sha"),
                        rs.getString("content"),
                        rs.getDouble("score")
                ),
                vectorLiteral, queryText, repoId, branchId, topK
        );
    }

    private String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
