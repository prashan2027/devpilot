-- Adjust embedding vector dimension from 1536 to 768 for local Ollama (nomic-embed-text)
DROP INDEX IF EXISTS idx_code_chunks_embedding_hnsw;
ALTER TABLE code_chunks ALTER COLUMN embedding TYPE vector(768);
CREATE INDEX idx_code_chunks_embedding_hnsw ON code_chunks USING hnsw (embedding vector_cosine_ops);
