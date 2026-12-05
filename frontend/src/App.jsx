import { useAuth } from './hooks/useAuth';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';

export default function App() {
  const { user, loading, logout } = useAuth();

  if (loading) {
    return (
      <div style={{ display: 'grid', placeItems: 'center', minHeight: '100vh', color: '#94a3b8' }}>
        Loading Devpilot...
      </div>
    );
  }

  return user ? <DashboardPage user={user} onLogout={logout} /> : <LoginPage />;
}
