export function PullRequestPanel({ pullRequests, onTriggerReview }) {
  return (
    <div style={{ padding: '2rem', color: '#94a3b8' }}>
      <h2 style={{ color: '#e2e8f0', marginBottom: '0.75rem' }}>AI Pull Request Reviews</h2>
      {pullRequests.length === 0 ? (
        <p>Connect a repository to inspect open pull requests and trigger context-aware AI code reviews.</p>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
          {pullRequests.map((pr) => (
            <div
              key={pr.id}
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                padding: '1rem',
                background: '#111827',
                border: '1px solid #1f2937',
                borderRadius: 8,
              }}
            >
              <div>
                <div style={{ color: '#e2e8f0', fontWeight: 600 }}>
                  #{pr.prNumber} {pr.title}
                </div>
                <div style={{ fontSize: '0.85rem', marginTop: '0.25rem' }}>
                  {pr.sourceBranch} → {pr.targetBranch} · by @{pr.authorUsername}
                </div>
              </div>
              <button
                onClick={() => onTriggerReview(pr.prNumber)}
                style={{
                  background: '#2563eb',
                  color: '#fff',
                  border: 'none',
                  padding: '0.5rem 1rem',
                  borderRadius: 6,
                  cursor: 'pointer',
                  fontWeight: 600,
                }}
              >
                Run AI Review
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
