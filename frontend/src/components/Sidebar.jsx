import { LogOut, Plus, Terminal } from 'lucide-react';

export function Sidebar({
  user,
  repos,
  githubRepos,
  showImport,
  onToggleImport,
  onConnectRepo,
  selectedRepo,
  onSelectRepo,
  onLogout,
}) {
  return (
    <aside
      style={{
        width: 280,
        background: '#111827',
        borderRight: '1px solid #1f2937',
        padding: '1rem',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
      }}
    >
      <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem', overflowY: 'auto' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', fontWeight: 700, fontSize: '1.1rem' }}>
          <Terminal size={20} color="#60a5fa" />
          <span>Devpilot</span>
        </div>

        <div>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '0.5rem' }}>
            <span style={{ fontSize: '0.75rem', color: '#94a3b8', textTransform: 'uppercase' }}>
              Repositories
            </span>
            <button
              onClick={onToggleImport}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '0.25rem',
                fontSize: '0.75rem',
                background: '#1e293b',
                color: '#93c5fd',
                border: 'none',
                borderRadius: 4,
                padding: '0.2rem 0.5rem',
                cursor: 'pointer',
              }}
            >
              <Plus size={12} /> Connect
            </button>
          </div>

          {showImport && (
            <div style={{ marginBottom: '0.75rem', padding: '0.5rem', background: '#0f172a', borderRadius: 6, border: '1px solid #1e293b', maxHeight: 200, overflowY: 'auto' }}>
              <div style={{ fontSize: '0.72rem', color: '#94a3b8', marginBottom: '0.35rem' }}>
                Select a GitHub repo to connect:
              </div>
              {githubRepos.length === 0 ? (
                <div style={{ fontSize: '0.8rem', color: '#64748b' }}>Loading GitHub repos...</div>
              ) : (
                githubRepos.map((ghRepo) => (
                  <button
                    key={ghRepo.id}
                    onClick={() => onConnectRepo(ghRepo)}
                    style={{
                      width: '100%',
                      textAlign: 'left',
                      padding: '0.35rem 0.5rem',
                      borderRadius: 4,
                      border: 'none',
                      background: 'transparent',
                      color: '#cbd5e1',
                      fontSize: '0.8rem',
                      cursor: 'pointer',
                    }}
                  >
                    + {ghRepo.full_name}
                  </button>
                ))
              )}
            </div>
          )}

          {repos.length === 0 ? (
            <p style={{ fontSize: '0.85rem', color: '#64748b' }}>
              No repositories connected yet. Click Connect above.
            </p>
          ) : (
            repos.map((repo) => (
              <button
                key={repo.id}
                onClick={() => onSelectRepo(repo)}
                style={{
                  width: '100%',
                  textAlign: 'left',
                  padding: '0.55rem 0.75rem',
                  borderRadius: 6,
                  border: 'none',
                  cursor: 'pointer',
                  background: selectedRepo?.id === repo.id ? '#1e293b' : 'transparent',
                  color: '#e2e8f0',
                  marginBottom: '0.25rem',
                }}
              >
                {repo.fullName}
              </button>
            ))
          )}
        </div>
      </div>

      <div style={{ borderTop: '1px solid #1f2937', paddingTop: '0.85rem', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <span style={{ fontSize: '0.85rem', color: '#cbd5e1' }}>@{user.username}</span>
        <button
          onClick={onLogout}
          title="Sign out"
          style={{
            background: 'transparent',
            border: 'none',
            color: '#94a3b8',
            cursor: 'pointer',
            display: 'flex',
            alignItems: 'center',
          }}
        >
          <LogOut size={16} />
        </button>
      </div>
    </aside>
  );
}
