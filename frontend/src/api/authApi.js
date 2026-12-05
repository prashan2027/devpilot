import { apiRequest } from './client';

export const authApi = {
  getCurrentUser: () => apiRequest('/api/auth/me'),
  logout: () => apiRequest('/api/auth/logout', { method: 'POST' }),
};
