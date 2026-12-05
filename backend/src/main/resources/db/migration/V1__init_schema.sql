-- Enable required PostgreSQL extensions
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users (GitHub OAuth)
CREATE TABLE users (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    github_id               BIGINT NOT NULL UNIQUE,
    username                VARCHAR(255) NOT NULL,
    email                   VARCHAR(255),
    avatar_url              TEXT,
    encrypted_access_token  TEXT NOT NULL,
    token_expires_at        TIMESTAMPTZ,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. Connected GitHub Repositories
CREATE TABLE repositories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    github_repo_id  BIGINT NOT NULL,
    owner           VARCHAR(255) NOT NULL,
    name            VARCHAR(255) NOT NULL,
    full_name       VARCHAR(512) NOT NULL,
    description     TEXT,
    is_private      BOOLEAN NOT NULL DEFAULT false,
    default_branch  VARCHAR(255) NOT NULL DEFAULT 'main',
    html_url        TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, github_repo_id)
);

-- 3. Multi-Branch Support
CREATE TABLE repo_branches (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    repo_id         UUID NOT NULL REFERENCES repositories(id) ON DELETE CASCADE,
    branch_name     VARCHAR(255) NOT NULL,
    head_sha        VARCHAR(64),
    sync_status     VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, SYNCING, READY, FAILED
    total_files     INT NOT NULL DEFAULT 0,
    total_chunks    INT NOT NULL DEFAULT 0,
    last_synced_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (repo_id, branch_name)
);

-- 4. Branch Sync Jobs (Progress & Error Tracking)
CREATE TABLE repo_sync_jobs (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id         UUID NOT NULL REFERENCES repo_branches(id) ON DELETE CASCADE,
    trigger_type      VARCHAR(32) NOT NULL DEFAULT 'MANUAL', -- MANUAL, WEBHOOK, SCHEDULED
    target_commit_sha VARCHAR(64),
    status            VARCHAR(32) NOT NULL DEFAULT 'QUEUED', -- QUEUED, RUNNING, COMPLETED, FAILED
    files_total       INT NOT NULL DEFAULT 0,
    files_processed   INT NOT NULL DEFAULT 0,
    chunks_created    INT NOT NULL DEFAULT 0,
    error_message     TEXT,
    started_at        TIMESTAMPTZ,
    completed_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 5. Indexed Repository Files (Incremental Diffing via blob_sha)
CREATE TABLE repo_files (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id   UUID NOT NULL REFERENCES repo_branches(id) ON DELETE CASCADE,
    file_path   TEXT NOT NULL,
    blob_sha    VARCHAR(64) NOT NULL,
    language    VARCHAR(64),
    line_count  INT NOT NULL DEFAULT 0,
    byte_size   INT NOT NULL DEFAULT 0,
    is_ignored  BOOLEAN NOT NULL DEFAULT false,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (branch_id, file_path)
);

-- 6. Code Chunks (Hybrid Vector + Full-Text Search)
CREATE TABLE code_chunks (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    repo_id      UUID NOT NULL REFERENCES repositories(id) ON DELETE CASCADE,
    branch_id    UUID NOT NULL REFERENCES repo_branches(id) ON DELETE CASCADE,
    file_id      UUID NOT NULL REFERENCES repo_files(id) ON DELETE CASCADE,
    chunk_index  INT NOT NULL,
    start_line   INT NOT NULL,
    end_line     INT NOT NULL,
    symbol_name  VARCHAR(255),
    chunk_type   VARCHAR(32) NOT NULL DEFAULT 'BLOCK', -- CLASS, METHOD, BLOCK, CONFIG, DOC
    content      TEXT NOT NULL,
    token_count  INT NOT NULL DEFAULT 0,
    embedding    vector(1536),
    search_tsv   tsvector GENERATED ALWAYS AS (
        to_tsvector('english', coalesce(symbol_name, '') || ' ' || content)
    ) STORED,
    commit_sha   VARCHAR(64) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 7. Chat Sessions (Scoped to Repository & Branch)
CREATE TABLE chat_sessions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    repo_id     UUID NOT NULL REFERENCES repositories(id) ON DELETE CASCADE,
    branch_id   UUID REFERENCES repo_branches(id) ON DELETE SET NULL,
    title       VARCHAR(255) NOT NULL DEFAULT 'New Conversation',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 8. Chat Messages
CREATE TABLE chat_messages (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id         UUID NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    role               VARCHAR(16) NOT NULL, -- USER, ASSISTANT, SYSTEM
    content            TEXT NOT NULL,
    model_used         VARCHAR(128),
    prompt_tokens      INT,
    completion_tokens  INT,
    latency_ms         INT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 9. Message Citations (Snapshot fields preserve history across re-syncs)
CREATE TABLE message_citations (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id       UUID NOT NULL REFERENCES chat_messages(id) ON DELETE CASCADE,
    chunk_id         UUID REFERENCES code_chunks(id) ON DELETE SET NULL,
    citation_index   INT NOT NULL,
    relevance_score  DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    branch_name      VARCHAR(255) NOT NULL,
    file_path        TEXT NOT NULL,
    start_line       INT NOT NULL,
    end_line         INT NOT NULL,
    commit_sha       VARCHAR(64) NOT NULL,
    snippet_preview  TEXT NOT NULL
);

-- 10. Message Feedback (RAG Quality Tracking)
CREATE TABLE message_feedback (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id  UUID NOT NULL UNIQUE REFERENCES chat_messages(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    rating      VARCHAR(16) NOT NULL, -- THUMBS_UP, THUMBS_DOWN
    comment     TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 11. AI Pull Request Reviews
CREATE TABLE pull_requests (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    repo_id          UUID NOT NULL REFERENCES repositories(id) ON DELETE CASCADE,
    pr_number        INT NOT NULL,
    title            TEXT NOT NULL,
    author_username  VARCHAR(255) NOT NULL,
    source_branch    VARCHAR(255) NOT NULL,
    target_branch    VARCHAR(255) NOT NULL,
    head_sha         VARCHAR(64) NOT NULL,
    base_sha         VARCHAR(64) NOT NULL,
    state            VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, CLOSED, MERGED
    html_url         TEXT NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (repo_id, pr_number)
);

CREATE TABLE pr_reviews (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    pull_request_id      UUID NOT NULL REFERENCES pull_requests(id) ON DELETE CASCADE,
    reviewed_commit_sha  VARCHAR(64) NOT NULL,
    status               VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, RUNNING, COMPLETED, FAILED
    summary              TEXT,
    risk_level           VARCHAR(16), -- LOW, MEDIUM, HIGH
    model_used           VARCHAR(128),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at         TIMESTAMPTZ
);

CREATE TABLE pr_review_comments (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    review_id         UUID NOT NULL REFERENCES pr_reviews(id) ON DELETE CASCADE,
    file_path         TEXT NOT NULL,
    line_number       INT,
    severity          VARCHAR(16) NOT NULL DEFAULT 'INFO', -- INFO, WARNING, CRITICAL
    category          VARCHAR(32) NOT NULL DEFAULT 'BUG',  -- BUG, SECURITY, PERFORMANCE, STYLE, ARCHITECTURE
    comment_body      TEXT NOT NULL,
    suggested_fix     TEXT,
    posted_to_github  BOOLEAN NOT NULL DEFAULT false,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Indexes for fast retrieval & filtering
CREATE INDEX idx_repo_branches_repo_id ON repo_branches(repo_id);
CREATE INDEX idx_repo_sync_jobs_branch_id ON repo_sync_jobs(branch_id, created_at DESC);
CREATE INDEX idx_repo_files_branch_sha ON repo_files(branch_id, blob_sha);

CREATE INDEX idx_code_chunks_branch_file ON code_chunks(branch_id, file_id);
CREATE INDEX idx_code_chunks_embedding_hnsw ON code_chunks USING hnsw (embedding vector_cosine_ops);
CREATE INDEX idx_code_chunks_search_tsv ON code_chunks USING gin (search_tsv);

CREATE INDEX idx_chat_sessions_user_repo ON chat_sessions(user_id, repo_id, updated_at DESC);
CREATE INDEX idx_chat_messages_session ON chat_messages(session_id, created_at ASC);
CREATE INDEX idx_message_citations_message ON message_citations(message_id);

CREATE INDEX idx_pull_requests_repo ON pull_requests(repo_id, pr_number DESC);
CREATE INDEX idx_pr_reviews_pr ON pr_reviews(pull_request_id, created_at DESC);
CREATE INDEX idx_pr_review_comments_review ON pr_review_comments(review_id);
