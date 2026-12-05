import { useState } from 'react';
import { useAuth } from '../auth/AuthContext';

interface Message { role: 'user' | 'assistant'; content: string; }

export const ChatWidget = () => {
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
  
  const [messages, setMessages] = useState<Message[]>([
    { 
      role: 'assistant', 
      content: 'Hi! I am the SwiftDrop Assistant. I can help you track a parcel (give me a tracking number like SD7K2M9QX4LP) or estimate a delivery fee (say something like "how much to send 2kg from Colombo to Kandy").' 
    }
  ]);
  
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);

  if (!user) return null;

  const send = async () => {
    if (!input.trim() || loading) return;
    
    const userMsg: Message = { role: 'user', content: input };
    const updatedMessages = [...messages, userMsg];
    
    setMessages(updatedMessages);
    setInput('');
    setLoading(true);

    const token =
      localStorage.getItem('swiftdrop_access_token') ||
      sessionStorage.getItem('swiftdrop_access_token') ||
      localStorage.getItem('swiftdrop_token') ||
      localStorage.getItem('token') ||
      localStorage.getItem('jwt');

    try {
      const res = await fetch('/api/v1/ai/chat', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({ messages: updatedMessages }),
      });

      if (!res.ok) throw new Error(`HTTP ${res.status}`);

      const data = await res.json();
      setMessages(prev => [
        ...prev,
        { role: 'assistant', content: data.reply ?? 'No response.' },
      ]);
    } catch (err) {
      console.error('Chat error:', err);
      setMessages(prev => [
        ...prev,
        { role: 'assistant', content: 'Sorry, I could not reach the assistant.' },
      ]);
    } finally {
      setLoading(false);
    }
  };

  if (!open) {
    return (
      <button
        onClick={() => setOpen(true)}
        className="fixed bottom-6 right-6 bg-coral text-white rounded-full w-14 h-14 shadow-lg flex items-center justify-center text-2xl hover:bg-coral/90 z-50"
        aria-label="Open chat"
      >
        💬
      </button>
    );
  }

  return (
    <div className="fixed bottom-0 right-0 w-full h-[80vh] sm:bottom-6 sm:right-6 sm:w-96 sm:h-[500px] bg-white sm:rounded-2xl shadow-2xl border-t sm:border border-ink/10 flex flex-col z-50">
      <div className="flex justify-between items-center p-4 border-b border-ink/10 bg-mist sm:bg-white sm:rounded-t-2xl">
        <h3 className="font-display font-bold text-ink">SwiftDrop Assistant</h3>
        <button onClick={() => setOpen(false)} className="text-ink/60 hover:text-ink text-lg" aria-label="Close chat">✕</button>
      </div>
      <div className="flex-1 overflow-y-auto p-4 space-y-3">
        {messages.map((m, i) => (
          <div key={i} className={`flex ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}>
            <div className={`max-w-[85%] rounded-2xl px-3 py-2 text-sm whitespace-pre-wrap ${
              m.role === 'user' ? 'bg-coral text-white' : 'bg-mist text-ink'
            }`}>
              {m.content}
            </div>
          </div>
        ))}
        {loading && <div className="text-sm text-ink/50 italic">Thinking...</div>}
      </div>
      <div className="p-3 border-t border-ink/10 flex gap-2 pb-safe">
        <input
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && send()}
          placeholder="Ask a question..."
          className="flex-1 rounded-xl border border-ink/15 px-3 py-2 text-sm focus:outline-none focus:border-coral"
        />
        <button onClick={send} disabled={loading} className="bg-coral text-white rounded-xl px-4 text-sm font-semibold disabled:opacity-60 hover:bg-coral/90 transition">
          Send
        </button>
      </div>
    </div>
  );
};
