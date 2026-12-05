import { apiRequest } from './client';

export const chatApi = {
  listSessions: (repoId) => apiRequest(`/api/repos/${repoId}/chat/sessions`),

  streamQuestion: (repoId, { question, branch }, signal) =>
    fetch(`/api/repos/${repoId}/chat/stream`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'include',
      body: JSON.stringify({ question, branch }),
      signal,
    }),
};
