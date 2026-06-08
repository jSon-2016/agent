/**
 * 后端 API 封装：JWT Bearer 认证、自动 Refresh、错误处理与各业务接口。
 */
import { authSession, AUTH_FETCH_INIT } from '../auth/authSession';
import { getDeviceName, getOrCreateDeviceId } from '../utils/device';
import type {
  AgentResponse,
  AgentTraceRecord,
  AppSettings,
  ChatRequest,
  ChatStreamHandlers,
  ChatStreamPayload,
  ConversationListResponse,
  ConversationSummary,
  IntentClassifyResponse,
  KnowledgeSearchResponse,
  RagEvalReport,
  TokenResponse,
  WorkOrderRequest,
} from '../types';

/**
 * 接口调用失败时抛出的错误，携带 HTTP 状态码（若有）。
 */
export class ApiError extends Error {
  constructor(
    message: string,
    /** HTTP 状态码，如 401、403 */
    public status?: number
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

/**
 * 构造请求头：仅 Authorization Bearer（须先 JWT 登录）。
 */
function headers(settings: AppSettings): HeadersInit {
  const h: Record<string, string> = {
    'Content-Type': 'application/json',
  };
  const token = settings.accessToken?.trim();
  if (token) {
    h['Authorization'] = `Bearer ${token}`;
  }
  return h;
}

type RequestOptions = {
  /** 为 true 时不触发全局 401 重新登录提示（用于 /me 启动校验） */
  silent?: boolean;
  /** 内部重试标记，避免 refresh 失败后无限循环 */
  retried?: boolean;
};

/**
 * 通用 fetch 封装：拼接 baseUrl、解析 JSON、非 2xx 转 ApiError。
 * Access Token 过期时自动尝试 Refresh 并重试一次。
 */
async function request<T>(
  settings: AppSettings,
  path: string,
  init?: RequestInit,
  opts?: RequestOptions
): Promise<T> {
  return executeRequest<T>(settings, path, init, opts);
}

async function executeRequest<T>(
  settings: AppSettings,
  path: string,
  init?: RequestInit,
  opts?: RequestOptions
): Promise<T> {
  const hadToken = !!settings.accessToken?.trim();
  const base = settings.baseUrl.replace(/\/$/, '');
  const url = `${base}${path}`;
  const res = await fetch(url, {
    ...AUTH_FETCH_INIT,
    ...init,
    headers: {
      ...headers(settings),
      ...(init?.headers as Record<string, string>),
    },
  });
  const text = await res.text();
  let body: unknown = null;
  if (text) {
    try {
      body = JSON.parse(text);
    } catch {
      body = text;
    }
  }
  if (!res.ok) {
    const msg =
      typeof body === 'object' && body !== null && 'data' in body
        ? String((body as AgentResponse).data)
        : typeof body === 'object' && body !== null && 'message' in body
          ? String((body as { message: string }).message)
          : typeof body === 'string'
            ? body
            : res.statusText;

    const isAuthPath =
      path === '/api/auth/login' ||
      path === '/api/auth/refresh' ||
      path === '/api/auth/logout' ||
      path === '/api/auth/logout-all';

    if (res.status === 401 && !opts?.retried && !isAuthPath) {
      const refreshed = await authSession.tryRefreshTokens();
      if (refreshed) {
        const latest = authSession.getSettings() ?? settings;
        return executeRequest<T>(latest, path, init, { ...opts, retried: true });
      }
    }

    if (res.status === 401 && !opts?.silent && !isAuthPath) {
      authSession.notify({
        hadToken,
        message: hadToken
          ? msg || '登录已过期，请重新登录'
          : msg || '请先登录',
      });
    }

    throw new ApiError(msg || `HTTP ${res.status}`, res.status);
  }
  return body as T;
}

/** 对外暴露的 API 方法集合 */
export const api = {
  /** 登录（Refresh Token 写入 HttpOnly Cookie） */
  login(settings: AppSettings, userId: string, password: string) {
    return request<TokenResponse>(settings, '/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({
        userId,
        password,
        deviceId: getOrCreateDeviceId(),
        deviceName: getDeviceName(),
      }),
    });
  },

  /** Refresh Token 续期（Cookie 自动携带） */
  refresh(settings: AppSettings) {
    return request<TokenResponse>(settings, '/api/auth/refresh', {
      method: 'POST',
      body: '{}',
    });
  },

  /** 登出当前设备 */
  logout(settings: AppSettings) {
    return request<AgentResponse>(settings, '/api/auth/logout', {
      method: 'POST',
      body: '{}',
    });
  },

  /** 登出全部设备 */
  logoutAll(settings: AppSettings) {
    return request<AgentResponse>(settings, '/api/auth/logout-all', {
      method: 'POST',
      body: '{}',
    });
  },

  /** 当前登录用户（校验 Token） */
  me(settings: AppSettings, opts?: RequestOptions) {
    return request<TokenResponse>(settings, '/api/auth/me', { method: 'GET' }, opts);
  },

  /** 智能对话（需 JWT + conversationId） */
  chat(settings: AppSettings, req: ChatRequest) {
    return request<AgentResponse>(settings, '/api/agent/chat', {
      method: 'POST',
      body: JSON.stringify({
        userId: settings.userId,
        conversationId: req.conversationId ?? settings.conversationId,
        message: req.message,
        thinkMode: req.thinkMode ?? settings.thinkMode,
      }),
    });
  },

  /**
   * 流式对话（SSE），逐段回调 delta；失败时抛出 ApiError。
   */
  async chatStream(
    settings: AppSettings,
    req: ChatRequest,
    handlers: ChatStreamHandlers,
    retried = false
  ): Promise<void> {
    const base = settings.baseUrl.replace(/\/$/, '');
    const url = `${base}/api/agent/chat/stream`;
    const res = await fetch(url, {
      ...AUTH_FETCH_INIT,
      method: 'POST',
      headers: {
        ...headers(settings),
        Accept: 'text/event-stream',
      },
      body: JSON.stringify({
        userId: settings.userId,
        conversationId: req.conversationId ?? settings.conversationId,
        message: req.message,
        thinkMode: req.thinkMode ?? settings.thinkMode,
      }),
    });

    if (!res.ok) {
      const text = await res.text();
      let msg = res.statusText;
      try {
        const body = JSON.parse(text) as AgentResponse;
        if (body.data) msg = body.data;
      } catch {
        if (text) msg = text;
      }

      if ((res.status === 401 || res.status === 403) && !retried) {
        const refreshed = await authSession.tryRefreshTokens();
        if (refreshed) {
          const latest = authSession.getSettings() ?? settings;
          return api.chatStream(latest, req, handlers, true);
        }
      }

      if (res.status === 401 || res.status === 403) {
        authSession.notify({
          hadToken: !!settings.accessToken?.trim(),
          message: msg || '请先登录',
        });
      }
      throw new ApiError(msg || `HTTP ${res.status}`, res.status);
    }

    if (!res.body) {
      throw new ApiError('流式响应为空');
    }

    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    const processEvent = (raw: string) => {
      const lines = raw.split('\n');
      for (const line of lines) {
        if (!line.startsWith('data:')) continue;
        const json = line.slice(5).trim();
        if (!json) continue;
        let payload: ChatStreamPayload;
        try {
          payload = JSON.parse(json) as ChatStreamPayload;
        } catch {
          continue;
        }
        switch (payload.type) {
          case 'meta':
            handlers.onMeta?.(payload);
            break;
          case 'delta':
            if (payload.content) handlers.onDelta(payload.content);
            break;
          case 'done':
            handlers.onDone?.(payload);
            break;
          case 'error':
            handlers.onError?.(payload.content || '流式输出失败');
            break;
        }
      }
    };

    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const parts = buffer.split('\n\n');
      buffer = parts.pop() ?? '';
      for (const part of parts) {
        if (part.trim()) processEvent(part);
      }
    }
    if (buffer.trim()) processEvent(buffer);
  },

  listConversations(settings: AppSettings) {
    return request<ConversationListResponse>(settings, '/api/agent/conversations', {
      method: 'GET',
    });
  },

  getCurrentConversation(settings: AppSettings) {
    return request<ConversationSummary>(settings, '/api/agent/conversations/current', {
      method: 'GET',
    });
  },

  createConversation(settings: AppSettings, title?: string) {
    return request<ConversationSummary>(settings, '/api/agent/conversations', {
      method: 'POST',
      body: JSON.stringify(title ? { title } : {}),
    });
  },

  clearMemory(settings: AppSettings, conversationId: string) {
    return request<AgentResponse>(
      settings,
      `/api/agent/conversations/${encodeURIComponent(conversationId)}/memory`,
      { method: 'DELETE' }
    );
  },

  getMode(settings: AppSettings) {
    return request<import('../types').AgentModeResponse>(settings, '/api/agent/mode', {
      method: 'GET',
    });
  },

  searchKnowledge(settings: AppSettings, q: string, mode: 'hybrid' | 'keyword' | 'vector' = 'hybrid') {
    const params = new URLSearchParams({ q, mode });
    return request<KnowledgeSearchResponse>(
      settings,
      `/api/agent/knowledge/search?${params}`,
      { method: 'GET' }
    );
  },

  evalKnowledge(settings: AppSettings) {
    return request<RagEvalReport>(settings, '/api/agent/knowledge/eval', { method: 'GET' });
  },

  reloadKnowledge(settings: AppSettings) {
    return request<KnowledgeSearchResponse>(settings, '/api/agent/knowledge/reload', {
      method: 'POST',
    });
  },

  getTrace(settings: AppSettings, params: { conversationId?: string; traceId?: string }) {
    const q = new URLSearchParams();
    if (params.conversationId?.trim()) q.set('conversationId', params.conversationId.trim());
    if (params.traceId?.trim()) q.set('traceId', params.traceId.trim());
    return request<AgentTraceRecord[]>(settings, `/api/agent/trace?${q}`, { method: 'GET' });
  },

  classifyIntent(settings: AppSettings, message: string) {
    return request<IntentClassifyResponse>(settings, '/api/agent/intent/classify', {
      method: 'POST',
      body: JSON.stringify({ message }),
    });
  },

  submitWorkOrder(settings: AppSettings, req: WorkOrderRequest) {
    return request<AgentResponse>(settings, '/api/agent/workorder/test-send', {
      method: 'POST',
      body: JSON.stringify({
        ...req,
        userId: settings.userId,
      }),
    });
  },
};
