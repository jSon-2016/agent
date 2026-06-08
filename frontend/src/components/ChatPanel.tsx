/**
 * 智能对话面板：会话选择、消息列表、思考模式开关、发送与清空记忆。
 */
import { useEffect, useRef, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AppSettings, ConversationSummary } from '../types';
import { hasJwt } from '../utils/auth';

/** 单条聊天消息 */
interface Message {
  id: string;
  role: 'user' | 'assistant';
  text: string;
}

/** 空状态快捷提问 */
const SUGGESTIONS = [
  '退货政策是什么？',
  '帮我查订单 ORD-2024-001',
  '我要对 ORD-2024-001 申请退款，原因是商品有瑕疵',
];

interface Props {
  settings: AppSettings;
  onThinkModeChange: (thinkMode: boolean) => void;
  onConversationChange: (conversationId: string) => void;
  conversations: ConversationSummary[];
  conversationsLoading: boolean;
  onCreateConversation: () => Promise<void>;
}

export function ChatPanel({
  settings,
  onThinkModeChange,
  onConversationChange,
  conversations,
  conversationsLoading,
  onCreateConversation,
}: Props) {
  const conversationId = settings.conversationId ?? '';
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setMessages([]);
    setError(null);
  }, [conversationId]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, loading]);

  const send = async (text: string) => {
    const trimmed = text.trim();
    if (!trimmed || loading) return;
    if (!hasJwt(settings)) {
      setError('请先 JWT 登录后再对话');
      return;
    }
    if (!conversationId) {
      setError('会话加载中，请稍候或点击「新建会话」');
      return;
    }
    setError(null);
    setInput('');
    const userMsg: Message = { id: crypto.randomUUID(), role: 'user', text: trimmed };
    setMessages((m) => [...m, userMsg]);
    setLoading(true);
    const assistantId = crypto.randomUUID();
    setMessages((m) => [...m, { id: assistantId, role: 'assistant', text: '' }]);
    try {
      await api.chatStream(
        settings,
        {
          userId: settings.userId,
          conversationId,
          message: trimmed,
          thinkMode: settings.thinkMode,
        },
        {
          onDelta: (chunk) => {
            setMessages((m) =>
              m.map((msg) =>
                msg.id === assistantId ? { ...msg, text: msg.text + chunk } : msg
              )
            );
          },
          onError: (message) => {
            setMessages((m) =>
              m.map((msg) =>
                msg.id === assistantId
                  ? { ...msg, text: msg.text || `⚠ ${message}` }
                  : msg
              )
            );
            setError(message);
          },
        }
      );
    } catch (e) {
      const msg = e instanceof ApiError ? e.message : '请求失败';
      setError(msg);
      setMessages((m) =>
        m.map((item) =>
          item.id === assistantId ? { ...item, text: item.text || `⚠ ${msg}` } : item
        )
      );
    } finally {
      setLoading(false);
    }
  };

  const clearMemory = async () => {
    if (!conversationId) return;
    if (!confirm('确定清空当前会话的对话记忆与工作记忆？')) return;
    setLoading(true);
    setError(null);
    try {
      const res = await api.clearMemory(settings, conversationId);
      setMessages([
        {
          id: crypto.randomUUID(),
          role: 'assistant',
          text: res.data,
        },
      ]);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '清空失败');
    } finally {
      setLoading(false);
    }
  };

  const handleCreate = async () => {
    setLoading(true);
    setError(null);
    try {
      await onCreateConversation();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '创建会话失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="panel chat-panel">
      <div className="panel-toolbar">
        <div className="toolbar-left">
          <div className="conversation-picker">
            <label>
              <span>会话</span>
              <select
                value={conversationId}
                onChange={(e) => onConversationChange(e.target.value)}
                disabled={loading || conversationsLoading || !conversations.length}
              >
                {!conversationId && <option value="">加载中…</option>}
                {conversations.map((c) => (
                  <option key={c.conversationId} value={c.conversationId}>
                    {c.title || c.conversationId.slice(0, 8)}
                  </option>
                ))}
              </select>
            </label>
            <button
              type="button"
              className="btn ghost"
              onClick={handleCreate}
              disabled={loading || conversationsLoading || !hasJwt(settings)}
            >
              新建会话
            </button>
          </div>
          <label className="think-toggle">
            <input
              type="checkbox"
              checked={settings.thinkMode}
              onChange={(e) => onThinkModeChange(e.target.checked)}
              disabled={loading}
            />
            <span className="think-slider" />
            <span className="think-label">
              思考模式
              <small>{settings.thinkMode ? '规划·工具·反思' : '关闭（FAQ 仍走严格准确）'}</small>
            </span>
          </label>
          {conversationId && (
            <code className="conv-id" title="用于 Trace 查询与记忆隔离">
              {conversationId}
            </code>
          )}
        </div>
        <button
          type="button"
          className="btn ghost"
          onClick={clearMemory}
          disabled={loading || !conversationId}
        >
          清空记忆
        </button>
      </div>

      <div className="messages">
        {messages.length === 0 && (
          <div className="empty-state">
            <p>
              默认<strong>严格准确模式</strong>：政策类 FAQ 只输出知识库原文，无命中则固定话术，不调大模型。
            </p>
            <p className="empty-sub">
              {settings.thinkMode
                ? '思考模式已开：查单、工单等工具类问题走「规划 → 工具 → 反思」。'
                : '思考模式关闭：工具类问题走快车道或单次 LLM + Tools。'}
            </p>
            <div className="chips">
              {SUGGESTIONS.map((s) => (
                <button
                  key={s}
                  type="button"
                  className="chip"
                  onClick={() => send(s)}
                  disabled={loading || !conversationId}
                >
                  {s}
                </button>
              ))}
            </div>
          </div>
        )}
        {messages.map((m) => (
          <div key={m.id} className={`bubble ${m.role}`}>
            <span className="bubble-label">{m.role === 'user' ? '你' : '小智'}</span>
            <div className="bubble-text">
              {m.text}
              {loading && m.role === 'assistant' && m.text === '' && (
                <span className="typing-cursor">▍</span>
              )}
            </div>
          </div>
        ))}
        {loading && messages[messages.length - 1]?.role !== 'assistant' && (
          <div className="bubble assistant">
            <span className="bubble-label">小智</span>
            <div className="bubble-text typing">
              {settings.thinkMode ? '规划中，请稍候…' : '处理中…'}
            </div>
          </div>
        )}
        <div ref={bottomRef} />
      </div>

      {error && <div className="error-banner">{error}</div>}

      <form
        className="composer"
        onSubmit={(e) => {
          e.preventDefault();
          send(input);
        }}
      >
        <textarea
          rows={2}
          placeholder="输入消息，Enter 发送，Shift+Enter 换行"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
              e.preventDefault();
              send(input);
            }
          }}
          disabled={loading || !conversationId}
        />
        <button type="submit" className="btn primary" disabled={loading || !input.trim() || !conversationId}>
          发送
        </button>
      </form>
    </div>
  );
}
