/**
 * 会话 Hook：登录后拉取/创建 UUID 会话，支持列表与新建。
 */
import { useCallback, useEffect, useRef, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AppSettings, ConversationSummary } from '../types';
import { hasJwt } from '../utils/auth';

export function useConversations(
  settings: AppSettings,
  update: (patch: Partial<AppSettings>) => void
) {
  const [conversations, setConversations] = useState<ConversationSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const settingsRef = useRef(settings);
  settingsRef.current = settings;

  const refreshList = useCallback(async () => {
    const s = settingsRef.current;
    if (!hasJwt(s)) {
      setConversations([]);
      return;
    }
    const res = await api.listConversations(s);
    setConversations(res.conversations);
  }, []);

  const ensureCurrent = useCallback(async () => {
    const s = settingsRef.current;
    if (!hasJwt(s)) {
      if (s.conversationId) {
        update({ conversationId: '' });
      }
      setConversations([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const current = await api.getCurrentConversation(s);
      if (current.conversationId !== s.conversationId) {
        update({ conversationId: current.conversationId });
      }
      const res = await api.listConversations(s);
      setConversations(res.conversations);
    } catch (e) {
      if (s.conversationId) {
        update({ conversationId: '' });
      }
      setError(e instanceof ApiError ? e.message : '加载会话失败');
    } finally {
      setLoading(false);
    }
  }, [update]);

  const createNew = useCallback(
    async (title?: string) => {
      const s = settingsRef.current;
      const created = await api.createConversation(s, title);
      update({ conversationId: created.conversationId });
      const res = await api.listConversations(s);
      setConversations(res.conversations);
      return created;
    },
    [update]
  );

  // 仅在登录用户或 Token 变化时加载，避免因 conversationId 写入 settings 而循环请求
  const accessToken = settings.accessToken?.trim() ?? '';
  const userId = settings.userId;

  useEffect(() => {
    if (!accessToken) {
      if (settingsRef.current.conversationId) {
        update({ conversationId: '' });
      }
      setConversations([]);
      return;
    }

    let cancelled = false;
    setLoading(true);
    setError(null);

    (async () => {
      try {
        const s = settingsRef.current;
        const current = await api.getCurrentConversation(s);
        if (cancelled) return;
        if (current.conversationId !== s.conversationId) {
          update({ conversationId: current.conversationId });
        }
        const res = await api.listConversations(s);
        if (!cancelled) {
          setConversations(res.conversations);
        }
      } catch (e) {
        if (cancelled) return;
        if (settingsRef.current.conversationId) {
          update({ conversationId: '' });
        }
        setError(e instanceof ApiError ? e.message : '加载会话失败');
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [accessToken, userId, update]);

  return {
    conversations,
    loading,
    error,
    ensureCurrent,
    createNew,
    refreshList,
  };
}
