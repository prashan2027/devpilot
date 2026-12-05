import { useState } from 'react';
import { FileCode2, Send } from 'lucide-react';
import ReactMarkdown from 'react-markdown';

export function ChatPanel({ selectedRepo, selectedBranch, messages, streaming, error, onSend }) {
  const [question, setQuestion] = useState('');

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!question.trim() || !selectedRepo || streaming) return;
    onSend(question);
    setQuestion('');
  };

  return (
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column', padding: '1.5rem', gap: '1rem' }}>
      <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: '1rem' }}>
        {messages.map((msg, idx) => (
          <div
            key={idx}
            style={{
              alignSelf: msg.role === 'user' ? 'flex-end' : 'flex-start',
              maxWidth: '75%',
              background: msg.role === 'user' ? '#1d4ed8' : '#111827',
              border: '1px solid #1f2937',
              padding: '0.85rem 1rem',
              borderRadius: 10,
              lineHeight: 1.6,
            }}
          >
            <ReactMarkdown>{msg.content}</ReactMarkdown>

            {msg.citations && msg.citations.length > 0 && (
              <div style={{ marginTop: '0.75rem', paddingTop: '0.6rem', borderTop: '1px solid #1f2937', display: 'flex', flexWrap: 'wrap', gap: '0.4rem' }}>
                {msg.citations.map((cite) => (
                  <span
                    key={cite.index}
                    title={`Commit ${cite.commitSha}`}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '0.3rem',
                      fontSize: '0.75rem',
                      background: '#1e293b',
                      color: '#93c5fd',
                      padding: '0.2rem 0.5rem',
                      borderRadius: 4,
                    }}
                  >
                    <FileCode2 size={12} />
                    [{cite.index}] {cite.filePath} (L{cite.startLine}-L{cite.endLine})
                  </span>
                ))}
              </div>
            )}
          </div>
        ))}
        {error && <div style={{ color: '#f87171', fontSize: '0.9rem' }}>{error}</div>}
      </div>

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '0.75rem' }}>
        <input
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={`Ask anything about ${selectedRepo?.fullName ?? 'your repository'} (${selectedBranch})...`}
          style={{
            flex: 1,
            padding: '0.85rem 1rem',
            borderRadius: 8,
            border: '1px solid #334155',
            background: '#0f172a',
            color: '#e2e8f0',
          }}
        />
        <button
          type="submit"
          disabled={streaming || !selectedRepo}
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '0.4rem',
            padding: '0 1.25rem',
            borderRadius: 8,
            border: 'none',
            background: '#2563eb',
            color: '#fff',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          <Send size={16} /> Ask
        </button>
      </form>
    </div>
  );
}
