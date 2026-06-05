/**
 * 顶栏：企业级双 Token 登录（Refresh 存 HttpOnly Cookie）。
 */
import { useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AppSettings } from '../types';

const USERS = [
  { id: 'user1', role: 'USER' },
  { id: 'vip01', role: 'VIP' },
  { id: 'admin01', role: 'ADMIN' },
];

interface Props {
  settings: AppSettings;
  onChange: (patch: Partial<AppSettings>) => void;
  authNotice?: string | null;
  authChecking?: boolean;
  onClearAuthNotice?: () => void;
  onLoginSuccess?: () => void;
}

export function SettingsBar({
  settings,
  onChange,
  authNotice,
  authChecking,
  onLoginSuccess,
}: Props) {
  const [password, setPassword] = useState('123456');
  const [loginMsg, setLoginMsg] = useState<string | null>(null);
  const [loggingIn, setLoggingIn] = useState(false);

  const isLoggedIn = !!settings.accessToken?.trim();

  const handleLogin = async () => {
    setLoggingIn(true);
    setLoginMsg(null);
    try {
      const res = await api.login(settings, settings.userId, password);
      onChange({
        userId: res.userId,
        accessToken: res.accessToken,
        role: res.role,
        sessionId: res.sessionId,
        conversationId: '',
      });
      setLoginMsg(`已登录 ${res.userId} (${res.role})`);
      onLoginSuccess?.();
    } catch (e) {
      onChange({ accessToken: '', role: undefined, sessionId: undefined, conversationId: '' });
      setLoginMsg(e instanceof ApiError ? e.message : '登录失败');
    } finally {
      setLoggingIn(false);
    }
  };

  const handleLogout = async () => {
    try {
      await api.logout(settings);
    } catch {
      /* 本地仍清 Token */
    }
    onChange({ accessToken: '', role: undefined, sessionId: undefined, conversationId: '' });
    setLoginMsg('已登出当前设备');
  };

  const handleLogoutAll = async () => {
    try {
      await api.logoutAll(settings);
    } catch {
      /* ignore */
    }
    onChange({ accessToken: '', role: undefined, sessionId: undefined, conversationId: '' });
    setLoginMsg('已登出全部设备');
  };

  return (
    <header className="settings-bar">
      <div className="brand">
        <span className="brand-icon">◇</span>
        <div>
          <h1>智能客服 Agent</h1>
          <p>企业级双 Token · 规划 · 工具 · 反思</p>
        </div>
      </div>
      <div className="settings-fields">
        <label>
          <span>API 地址</span>
          <input
            type="text"
            placeholder="留空走 Vite 代理 → :8080"
            value={settings.baseUrl}
            onChange={(e) => onChange({ baseUrl: e.target.value })}
          />
        </label>
        <label>
          <span>用户</span>
          <select
            value={settings.userId}
            onChange={(e) =>
              onChange({
                userId: e.target.value,
                accessToken: '',
                role: undefined,
                sessionId: undefined,
                conversationId: '',
              })
            }
          >
            {USERS.map((u) => (
              <option key={u.id} value={u.id}>
                {u.id} ({u.role})
              </option>
            ))}
          </select>
        </label>
        <label>
          <span>密码</span>
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleLogin()}
          />
        </label>
        <div className="auth-actions">
          <button type="button" className="btn primary" onClick={handleLogin} disabled={loggingIn || authChecking}>
            {loggingIn ? '登录中…' : authChecking ? '恢复会话…' : '登录'}
          </button>
          {isLoggedIn && (
            <>
              <button type="button" className="btn ghost" onClick={handleLogout} disabled={authChecking}>
                退出
              </button>
              <button type="button" className="btn ghost" onClick={handleLogoutAll} disabled={authChecking}>
                全设备退出
              </button>
            </>
          )}
        </div>
        {settings.conversationId && (
          <label className="conv-id-field">
            <span>conversationId</span>
            <code>{settings.conversationId}</code>
          </label>
        )}
        {settings.sessionId && (
          <label className="conv-id-field">
            <span>sessionId</span>
            <code>{settings.sessionId}</code>
          </label>
        )}
      </div>
      {loginMsg && <p className="login-hint">{loginMsg}</p>}
      {authNotice && !isLoggedIn && <p className="login-hint warn">{authNotice}</p>}
      {authChecking ? (
        <p className="login-hint">正在恢复登录状态…</p>
      ) : isLoggedIn ? (
        <p className="login-hint ok">
          已登录{settings.role ? ` · ${settings.role}` : ''} · Refresh 在 HttpOnly Cookie
        </p>
      ) : (
        <p className="login-hint warn">请先登录后再使用对话、工单等功能</p>
      )}
    </header>
  );
}
