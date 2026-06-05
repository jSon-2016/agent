/** 401 未授权事件，供全局提示重新登录 */
export type UnauthorizedEvent = {
  message: string;
  hadToken: boolean;
};

type Listener = (event: UnauthorizedEvent) => void;

export type SettingsAccessor = {
  get: () => import('../types').AppSettings;
  update: (patch: Partial<import('../types').AppSettings>) => void;
};

const listeners = new Set<Listener>();
let settingsAccessor: SettingsAccessor | null = null;
let refreshInFlight: Promise<boolean> | null = null;

/** 所有 auth 请求携带 Cookie（Refresh Token HttpOnly） */
export const AUTH_FETCH_INIT: RequestInit = { credentials: 'include' };

export const authSession = {
  subscribe(listener: Listener) {
    listeners.add(listener);
    return () => listeners.delete(listener);
  },
  notify(event: UnauthorizedEvent) {
    listeners.forEach((fn) => fn(event));
  },
  bindSettingsAccessor(accessor: SettingsAccessor) {
    settingsAccessor = accessor;
  },
  getSettings(): import('../types').AppSettings | null {
    return settingsAccessor?.get() ?? null;
  },
  /** 通过 HttpOnly Cookie 静默续期 Access Token */
  async tryRefreshTokens(): Promise<boolean> {
    if (!settingsAccessor) {
      return false;
    }
    if (!refreshInFlight) {
      refreshInFlight = performRefresh().finally(() => {
        refreshInFlight = null;
      });
    }
    return refreshInFlight;
  },
};

async function performRefresh(): Promise<boolean> {
  if (!settingsAccessor) {
    return false;
  }
  const settings = settingsAccessor.get();
  const base = settings.baseUrl.replace(/\/$/, '');
  try {
    const res = await fetch(`${base}/api/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'include',
      body: '{}',
    });
    const text = await res.text();
    let body: Record<string, unknown> | null = null;
    if (text) {
      try {
        body = JSON.parse(text) as Record<string, unknown>;
      } catch {
        body = null;
      }
    }
    if (!res.ok || !body?.accessToken) {
      return false;
    }
    settingsAccessor.update({
      accessToken: String(body.accessToken),
      userId: body.userId ? String(body.userId) : settings.userId,
      role: body.role ? String(body.role) : settings.role,
      sessionId: body.sessionId ? String(body.sessionId) : settings.sessionId,
    });
    return true;
  } catch {
    return false;
  }
}
