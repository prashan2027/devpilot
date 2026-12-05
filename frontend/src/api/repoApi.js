import { apiRequest } from './client';

export const repoApi = {
  listRepositories: () => apiRequest('/api/repos'),
  listGitHubRepositories: () => apiRequest('/api/repos/github'),
  connectRepository: (repo) =>
    apiRequest('/api/repos/connect', {
      method: 'POST',
      body: JSON.stringify({
        githubRepoId: repo.id,
        owner: repo.owner?.login,
        name: repo.name,
        fullName: repo.full_name,
        defaultBranch: repo.default_branch || 'main',
        htmlUrl: repo.html_url,
        isPrivate: Boolean(repo.private),
      }),
    }),
  listBranches: (repoId) => apiRequest(`/api/repos/${repoId}/branches`),
  syncBranch: (repoId, branchName) =>
    apiRequest(`/api/repos/${repoId}/branches/${encodeURIComponent(branchName)}/sync`, {
      method: 'POST',
    }),
  getSyncJob: (repoId, jobId) => apiRequest(`/api/repos/${repoId}/sync-jobs/${jobId}`),
};
