import ReactMarkdown from 'react-markdown';

export function PullRequestPanel({ pullRequests, reviewsByPr = {}, reviewingPr, onTriggerReview }) {
  return (
    <div style={{ padding: '2rem', color: '#94a3b8', overflowY: 'auto', flex: 1 }}>
      <h2 style={{ color: '#e2e8f0', marginBottom: '0.75rem' }}>AI Pull Request Reviews</h2>
      {pullRequests.length === 0 ? (
        <p>No open pull requests found for this repository. Open a PR on GitHub to trigger an AI review.</p>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {pullRequests.map((pr) => {
            const latestReview = reviewsByPr[pr.prNumber]?.[0];
            const isReviewing =
              reviewingPr === pr.prNumber ||
              latestReview?.status === 'PENDING' ||
              latestReview?.status === 'RUNNING';

            return (
              <div
                key={pr.id}
                style={{
                  padding: '1rem',
                  background: '#111827',
                  border: '1px solid #1f2937',
                  borderRadius: 8,
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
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
                    disabled={isReviewing}
                    style={{
                      background: isReviewing ? '#1e293b' : '#2563eb',
                      color: '#fff',
                      border: 'none',
                      padding: '0.5rem 1rem',
                      borderRadius: 6,
                      cursor: isReviewing ? 'wait' : 'pointer',
                      fontWeight: 600,
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {isReviewing ? 'Reviewing...' : 'Run AI Review'}
                  </button>
                </div>

                {latestReview && (
                  <div
                    style={{
                      marginTop: '0.9rem',
                      paddingTop: '0.75rem',
                      borderTop: '1px solid #1f2937',
                      fontSize: '0.9rem',
                      color: '#cbd5e1',
                    }}
                  >
                    <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '0.5rem', fontSize: '0.75rem' }}>
                      <span style={{ background: '#1e293b', padding: '0.15rem 0.5rem', borderRadius: 4 }}>
                        Status: {latestReview.status}
                      </span>
                      {latestReview.riskLevel && (
                        <span style={{ background: '#1e293b', padding: '0.15rem 0.5rem', borderRadius: 4 }}>
                          Risk: {latestReview.riskLevel}
                        </span>
                      )}
                    </div>
                    {latestReview.summary && <ReactMarkdown>{latestReview.summary}</ReactMarkdown>}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
