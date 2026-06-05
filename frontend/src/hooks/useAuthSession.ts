/**
 * 启动时校验 / 静默 Refresh（Cookie），并订阅 401 事件。
 */
import { useCallback, useEffect, useRef, useState } from 'react';
import { api, ApiError } from '../api/client';
import { authSession } from '../auth/authSession';
import type { AppSettings } from '../types';

export function useAuthSession(
  settings: AppSettings,
  update: (patch: Partial<AppSettings>) => void
) {
  const [authNotice, setAuthNotice] = useState<string | null>(null);
  const [checking, setChecking] = useState(true);
  const settingsRef = useRef(settings);
  settingsRef.current = settings;

  const clearAuthNotice = useCallback(() => setAuthNotice(null), []);

  useEffect(() => {
    authSession.bindSettingsAccessor({
      get: () => settingsRef.current,
      update,
    });
  }, [update]);

  useEffect(() => {
    let cancelled = false;

    (async () => {
      setChecking(true);
      try {
        if (settings.accessToken?.trim()) {
          const res = await api.me(settings, { silent: true });
          if (!cancelled) {
            update({ userId: res.userId, role: res.role });
            setAuthNotice(null);
          }
          return;
        }
        const refreshed = await authSession.tryRefreshTokens();
        if (cancelled) return;
        if (refreshed) {
          const latest = authSession.getSettings() ?? settings;
          const res = await api.me(latest, { silent: true });
          if (!cancelled) {
            update({ userId: res.userId, role: res.role });
            setAuthNotice(null);
          }
          return;
        }
      } catch (e) {
        if (cancelled) return;
        if (e instanceof ApiError && e.status === 401) {
          update({ accessToken: '', role: undefined, sessionId: undefined });
          setAuthNotice('登录已过期，请重新登录');
        }
      } finally {
        if (!cancelled) setChecking(false);
      }
    })();

    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    return authSession.subscribe(({ message, hadToken }) => {
      if (hadToken) {
        update({ accessToken: '', role: undefined, sessionId: undefined });
        setAuthNotice(message || '登录已过期，请重新登录');
      } else {
        setAuthNotice(message || '请先登录');
      }
    });
  }, [update]);

  return { authNotice, clearAuthNotice, checking };
}
