import { useCallback, useRef, useState } from 'react';
import { chatApi } from '../api/chatApi';

export function useStreamingChat(repoId, branch) {
  const [messages, setMessages] = useState([]);
  const [streaming, setStreaming] = useState(false);
  const [error, setError] = useState(null);
  const abortRef = useRef(null);

  const sendQuestion = useCallback(
    async (questionText) => {
      if (!questionText.trim() || !repoId || streaming) return;

      const question = questionText.trim();
      setError(null);
      setMessages((prev) => [
        ...prev,
        { role: 'user', content: question, citations: [] },
        { role: 'assistant', content: '', citations: [] },
      ]);
      setStreaming(true);

      const controller = new AbortController();
      abortRef.current = controller;

      try {
        const response = await chatApi.streamQuestion(
          repoId,
          { question, branch },
          controller.signal
        );

        if (!response.ok) {
          throw new Error(`Stream failed with status ${response.status}`);
        }

        const reader = response.body?.getReader();
        if (!reader) return;

        const decoder = new TextDecoder();
        let currentEvent = 'token';
        let buffer = '';

        while (true) {
          const { value, done } = await reader.read();
          if (done) break;

          buffer += decoder.decode(value, { stream: true });
          const lines = buffer.split('\n');
          buffer = lines.pop() ?? '';

          for (const rawLine of lines) {
            const line = rawLine.replace(/\r$/, '');
            if (line.startsWith('event:')) {
              currentEvent = line.slice(6).trim();
            } else if (line.startsWith('data:')) {
              const data = line.slice(5);
              if (data.trim() === '[DONE]') continue;

              if (currentEvent === 'citations') {
                try {
                  const citations = JSON.parse(data);
                  setMessages((prev) => {
                    const updated = [...prev];
                    const last = updated[updated.length - 1];
                    updated[updated.length - 1] = { ...last, citations };
                    return updated;
                  });
                } catch {
                  // Ignore malformed citation frame
                }
              } else {
                setMessages((prev) => {
                  const updated = [...prev];
                  const last = updated[updated.length - 1];
                  updated[updated.length - 1] = {
                    ...last,
                    content: last.content + data,
                  };
                  return updated;
                });
              }
            }
          }
        }
      } catch (err) {
        if (err.name !== 'AbortError') {
          setError(err.message || 'Failed to stream response');
        }
      } finally {
        setStreaming(false);
        abortRef.current = null;
      }
    },
    [repoId, branch, streaming]
  );

  const stopStream = useCallback(() => {
    abortRef.current?.abort();
  }, []);

  return { messages, streaming, error, sendQuestion, stopStream };
}
