import { GitBranch, GitPullRequest, MessageSquare, RefreshCw } from 'lucide-react';

export function Header({
  selectedRepo,
  branches,
  selectedBranch,
  onBranchChange,
  onSyncBranch,
  syncing,
  activeTab,
  onTabChange,
}) {
  const currentBranch = branches.find((b) => b.branchName === selectedBranch);
  const syncStatus = syncing ? 'SYNCING' : currentBranch?.syncStatus;

  return (
    <header
      style={{
        padding: '0.85rem 1.5rem',
        borderBottom: '1px solid #1f2937',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
      }}
    >
      <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
        <span style={{ fontWeight: 600 }}>
          {selectedRepo ? selectedRepo.fullName : 'Select a repository'}
        </span>

        {selectedRepo && (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '0.4rem',
              background: '#1e293b',
              padding: '0.3rem 0.6rem',
              borderRadius: 6,
              fontSize: '0.85rem',
            }}
          >
            <GitBranch size={14} />
            <select
              value={selectedBranch}
              onChange={(e) => onBranchChange(e.target.value)}
              style={{ background: '#1e293b', color: '#e2e8f0', border: 'none', outline: 'none' }}
            >
              <option value={selectedRepo.defaultBranch}>{selectedRepo.defaultBranch}</option>
              {branches
                .filter((b) => b.branchName !== selectedRepo.defaultBranch)
                .map((b) => (
                  <option key={b.id} value={b.branchName}>
                    {b.branchName}
                  </option>
                ))}
            </select>
            <button
              onClick={onSyncBranch}
              disabled={syncing}
              title="Sync & index branch"
              style={{
                background: 'transparent',
                border: 'none',
                color: syncing ? '#60a5fa' : '#94a3b8',
                cursor: syncing ? 'wait' : 'pointer',
                display: 'inline-flex',
                alignItems: 'center',
                gap: '0.3rem',
                fontSize: '0.75rem',
              }}
            >
              <RefreshCw size={13} />
              <span>{syncStatus || 'SYNC'}</span>
            </button>
          </div>
        )}
      </div>

      <div style={{ display: 'flex', gap: '0.5rem' }}>
        <button
          onClick={() => onTabChange('chat')}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '0.4rem',
            padding: '0.4rem 0.8rem',
            borderRadius: 6,
            border: 'none',
            cursor: 'pointer',
            background: activeTab === 'chat' ? '#2563eb' : '#1e293b',
            color: '#fff',
          }}
        >
          <MessageSquare size={15} /> Code Q&A
        </button>
        <button
          onClick={() => onTabChange('pulls')}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '0.4rem',
            padding: '0.4rem 0.8rem',
            borderRadius: 6,
            border: 'none',
            cursor: 'pointer',
            background: activeTab === 'pulls' ? '#2563eb' : '#1e293b',
            color: '#fff',
          }}
        >
          <GitPullRequest size={15} /> AI PR Reviews
        </button>
      </div>
    </header>
  );
}
