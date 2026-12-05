import { useEffect, useState } from 'react';
import { prApi } from '../api/prApi';
import { repoApi } from '../api/repoApi';
import { ChatPanel } from '../components/ChatPanel';
import { Header } from '../components/Header';
import { PullRequestPanel } from '../components/PullRequestPanel';
import { Sidebar } from '../components/Sidebar';
import { useStreamingChat } from '../hooks/useStreamingChat';

export function DashboardPage({ user, onLogout }) {
  const [repos, setRepos] = useState([]);
  const [githubRepos, setGithubRepos] = useState([]);
  const [showImport, setShowImport] = useState(false);
  const [selectedRepo, setSelectedRepo] = useState(null);
  const [branches, setBranches] = useState([]);
  const [selectedBranch, setSelectedBranch] = useState('main');
  const [pullRequests, setPullRequests] = useState([]);
  const [activeTab, setActiveTab] = useState('chat');

  const { messages, streaming, error, sendQuestion } = useStreamingChat(
    selectedRepo?.id,
    selectedBranch
  );

  useEffect(() => {
    repoApi
      .listRepositories()
      .then((data) => {
        setRepos(data);
        if (data.length > 0) {
          handleSelectRepo(data[0]);
        }
      })
      .catch(() => setRepos([]));
  }, []);

  const handleToggleImport = async () => {
    const next = !showImport;
    setShowImport(next);
    if (next && githubRepos.length === 0) {
      const list = await repoApi.listGitHubRepositories().catch(() => []);
      setGithubRepos(list);
    }
  };

  const handleConnectRepo = async (ghRepo) => {
    const connected = await repoApi.connectRepository(ghRepo);
    setRepos((prev) => (prev.some((r) => r.id === connected.id) ? prev : [connected, ...prev]));
    setShowImport(false);
    await handleSelectRepo(connected);
  };

  const handleSelectRepo = async (repo) => {
    setSelectedRepo(repo);
    setSelectedBranch(repo.defaultBranch);

    const [branchList, prList] = await Promise.all([
      repoApi.listBranches(repo.id).catch(() => []),
      prApi.listPullRequests(repo.id).catch(() => []),
    ]);

    setBranches(branchList);
    setPullRequests(prList);
  };

  const handleSyncBranch = async () => {
    if (!selectedRepo || !selectedBranch) return;
    await repoApi.syncBranch(selectedRepo.id, selectedBranch);
  };

  const handleTriggerReview = async (prNumber) => {
    if (!selectedRepo) return;
    await prApi.triggerReview(selectedRepo.id, prNumber);
  };

  return (
    <div style={{ display: 'flex', minHeight: '100vh' }}>
      <Sidebar
        user={user}
        repos={repos}
        githubRepos={githubRepos}
        showImport={showImport}
        onToggleImport={handleToggleImport}
        onConnectRepo={handleConnectRepo}
        selectedRepo={selectedRepo}
        onSelectRepo={handleSelectRepo}
        onLogout={onLogout}
      />

      <main style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
        <Header
          selectedRepo={selectedRepo}
          branches={branches}
          selectedBranch={selectedBranch}
          onBranchChange={setSelectedBranch}
          onSyncBranch={handleSyncBranch}
          activeTab={activeTab}
          onTabChange={setActiveTab}
        />

        {activeTab === 'chat' ? (
          <ChatPanel
            selectedRepo={selectedRepo}
            selectedBranch={selectedBranch}
            messages={messages}
            streaming={streaming}
            error={error}
            onSend={sendQuestion}
          />
        ) : (
          <PullRequestPanel
            pullRequests={pullRequests}
            onTriggerReview={handleTriggerReview}
          />
        )}
      </main>
    </div>
  );
}
