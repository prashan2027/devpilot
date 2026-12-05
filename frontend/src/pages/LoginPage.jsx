import { Terminal } from 'lucide-react';
import { API_BASE_URL } from '../api/client';

export function LoginPage() {
  return (
    <div style={{ display: 'grid', placeItems: 'center', minHeight: '100vh', padding: '2rem' }}>
      <div
        style={{
          maxWidth: 460,
          textAlign: 'center',
          background: '#111827',
          padding: '2.5rem',
          borderRadius: 16,
          border: '1px solid #1f2937',
        }}
      >
        <Terminal size={40} color="#60a5fa" style={{ margin: '0 auto 1rem' }} />
        <h1 style={{ fontSize: '1.75rem', marginBottom: '0.75rem' }}>Devpilot</h1>
        <p style={{ color: '#94a3b8', marginBottom: '1.5rem', lineHeight: 1.6 }}>
          AI-powered GitHub assistant for multi-branch RAG code search, streaming answers with citations, and automated PR reviews.
        </p>
        <a
          href={`${API_BASE_URL}/oauth2/authorization/github`}
          style={{
            display: 'inline-block',
            background: '#2563eb',
            color: '#fff',
            padding: '0.75rem 1.5rem',
            borderRadius: 8,
            textDecoration: 'none',
            fontWeight: 600,
          }}
        >
          Sign in with GitHub
        </a>
      </div>
    </div>
  );
}
