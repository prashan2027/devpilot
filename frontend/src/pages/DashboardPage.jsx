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
  const [reviewsByPr, setReviewsByPr] = useState({});
  const [reviewingPr, setReviewingPr] = useState(null);
  const [syncing, setSyncing] = useState(false);
  const [statusError, setStatusError] = useState(null);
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
      .catch((err) => {
        setRepos([]);
        setStatusError(err.message || 'Failed to load repositories');
      });
  }, []);

  const handleToggleImport = async () => {
    const next = !showImport;
    setShowImport(next);
    if (next && githubRepos.length === 0) {
      const list = await repoApi.listGitHubRepositories().catch((err) => {
        setStatusError(err.message || 'Failed to load GitHub repositories');
        return [];
      });
      setGithubRepos(list);
    }
  };

  const handleConnectRepo = async (ghRepo) => {
    try {
      setStatusError(null);
      const connected = await repoApi.connectRepository(ghRepo);
      setRepos((prev) => (prev.some((r) => r.id === connected.id) ? prev : [connected, ...prev]));
      setShowImport(false);
      await handleSelectRepo(connected);
    } catch (err) {
      setStatusError(err.message || 'Failed to connect repository');
    }
  };

  const handleSelectRepo = async (repo) => {
    setSelectedRepo(repo);
    setSelectedBranch(repo.defaultBranch);
    setReviewsByPr({});
    setStatusError(null);

    const [branchList, prList] = await Promise.all([
      repoApi.listBranches(repo.id).catch(() => []),
      prApi.listPullRequests(repo.id).catch(() => []),
    ]);

    setBranches(branchList);
    setPullRequests(prList);

    if (prList.length > 0) {
      const entries = await Promise.all(
        prList.map(async (pr) => {
          const reviews = await prApi.listReviews(repo.id, pr.prNumber).catch(() => []);
          return [pr.prNumber, reviews];
        })
      );
      setReviewsByPr(Object.fromEntries(entries));
    }
  };

  const handleSyncBranch = async () => {
    if (!selectedRepo || !selectedBranch || syncing) return;
    setSyncing(true);
    setStatusError(null);
    try {
      const job = await repoApi.syncBranch(selectedRepo.id, selectedBranch);
      for (let i = 0; i < 60; i++) {
        await new Promise((r) => setTimeout(r, 2000));
        const current = await repoApi.getSyncJob(selectedRepo.id, job.jobId);
        if (current.status === 'COMPLETED' || current.status === 'FAILED') {
          if (current.status === 'FAILED') {
            setStatusError(current.errorMessage || 'Branch sync failed');
          }
          break;
        }
      }
      const updatedBranches = await repoApi.listBranches(selectedRepo.id).catch(() => []);
      setBranches(updatedBranches);
    } catch (err) {
      setStatusError(err.message || 'Failed to sync branch');
    } finally {
      setSyncing(false);
    }
  };

  const handleTriggerReview = async (prNumber) => {
    if (!selectedRepo) return;
    setReviewingPr(prNumber);
    setStatusError(null);
    try {
      await prApi.triggerReview(selectedRepo.id, prNumber);
      for (let i = 0; i < 30; i++) {
        await new Promise((r) => setTimeout(r, 2000));
        const reviews = await prApi.listReviews(selectedRepo.id, prNumber);
        setReviewsByPr((prev) => ({ ...prev, [prNumber]: reviews }));
        const latest = reviews[0];
        if (latest && (latest.status === 'COMPLETED' || latest.status === 'FAILED')) {
          break;
        }
      }
    } catch (err) {
      setStatusError(err.message || 'Failed to run AI PR review');
    } finally {
      setReviewingPr(null);
    }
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
          syncing={syncing}
          activeTab={activeTab}
          onTabChange={setActiveTab}
        />

        {statusError && (
          <div style={{ padding: '0.6rem 1.5rem', background: '#450a0a', color: '#fca5a5', fontSize: '0.85rem' }}>
            {statusError}
          </div>
        )}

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
            reviewsByPr={reviewsByPr}
            reviewingPr={reviewingPr}
            onTriggerReview={handleTriggerReview}
          />
        )}
      </main>
    </div>
  );
}
