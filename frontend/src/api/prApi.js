import { apiRequest } from './client';

export const prApi = {
  listPullRequests: (repoId) => apiRequest(`/api/repos/${repoId}/pulls`),
  triggerReview: (repoId, prNumber) =>
    apiRequest(`/api/repos/${repoId}/pulls/${prNumber}/review`, {
      method: 'POST',
    }),
};
