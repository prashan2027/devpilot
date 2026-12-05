import { GitBranch, GitPullRequest, MessageSquare, RefreshCw } from 'lucide-react';

export function Header({
  selectedRepo,
  branches,
  selectedBranch,
  onBranchChange,
  onSyncBranch,
  activeTab,
  onTabChange,
}) {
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
              style={{ background: 'transparent', color: '#e2e8f0', border: 'none', outline: 'none' }}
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
              title="Sync branch"
              style={{ background: 'transparent', border: 'none', color: '#94a3b8', cursor: 'pointer', display: 'flex' }}
            >
              <RefreshCw size={13} />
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
