/**
 * 后端统一响应：code=200 表示成功，data 为文本内容。
 */
export interface AgentResponse {
  /** HTTP 业务状态码，成功一般为 200 */
  code: number;
  /** 响应正文（对话回复、提示信息等） */
  data: string;
}

/**
 * 智能对话请求体，对应 POST /api/agent/chat。
 */
export interface ChatRequest {
  /** 业务用户 ID，须与 JWT 身份一致 */
  userId: string;
  /** 服务端签发的会话 UUID */
  conversationId?: string;
  /** 用户输入的问题 */
  message: string;
  /** true=规划-反思闭环；false=知识库快车道 + 单次 LLM */
  thinkMode?: boolean;
}

/** SSE 流式对话事件（POST /api/agent/chat/stream） */
export interface ChatStreamPayload {
  type: 'meta' | 'delta' | 'done' | 'error';
  path?: string;
  content?: string;
}

export interface ChatStreamHandlers {
  onMeta?: (payload: ChatStreamPayload) => void;
  onDelta: (text: string) => void;
  onDone?: (payload: ChatStreamPayload) => void;
  onError?: (message: string) => void;
}

/**
 * 工单提交请求，对应 POST /api/agent/workorder/test-send。
 */
export interface WorkOrderRequest {
  /** 关联订单号 */
  orderId: string;
  /** 退款/投诉等原因说明 */
  reason?: string;
  /** 提交用户，一般由前端从 settings 注入 */
  userId?: string;
}

/**
 * 知识库单条命中结果。
 */
export interface KnowledgeHit {
  /** 匹配到的关键词（可含逗号分隔别名） */
  keywords: string;
  /** 知识库原文内容 */
  content: string;
}

/**
 * 知识库检索响应，对应 GET /api/agent/knowledge/search。
 */
export interface KnowledgeSearchResponse {
  code: number;
  /** 用户检索词 */
  question: string;
  /** 命中的条目列表 */
  hits: KnowledgeHit[];
  /** 命中内容拼接后的纯文本 */
  content: string;
}

/**
 * 前端全局设置，持久化在 localStorage。
 */
export interface AppSettings {
  /** 后端根地址，空字符串表示走 Vite 代理 */
  baseUrl: string;
  /** 当前登录用户 ID */
  userId: string;
  /** JWT Access Token（短效，调 API 用；Refresh 在 HttpOnly Cookie） */
  accessToken?: string;
  /** 服务端会话 ID */
  sessionId?: string;
  /** 登录后角色（USER / VIP / ADMIN） */
  role?: string;
  /** 服务端签发的会话 UUID（登录后自动获取） */
  conversationId?: string;
  /** 是否开启思考模式（规划-反思） */
  thinkMode: boolean;
}

/** 会话摘要，对应 GET/POST /api/agent/conversations */
export interface ConversationSummary {
  code: number;
  conversationId: string;
  userId: string;
  title: string;
  createdAt: string;
  updatedAt: string;
}

/** GET /api/agent/conversations 响应 */
export interface ConversationListResponse {
  code: number;
  conversations: ConversationSummary[];
}

/** RAG 评测单条用例结果 */
export interface RagEvalCaseResult {
  id: string;
  question: string;
  hit: boolean;
  topContent: string;
}

/** RAG 评测某检索模式汇总 */
export interface RagEvalModeSummary {
  mode: string;
  total: number;
  hits: number;
  hitRate: number;
  cases: RagEvalCaseResult[];
}

/** GET /api/agent/knowledge/eval 响应 */
export interface RagEvalReport {
  code: number;
  vectorAvailable: boolean;
  vectorUnavailableReason?: string;
  modes: RagEvalModeSummary[];
}

/** Agent 链路追踪单条记录 */
export interface AgentTraceRecord {
  id: number;
  traceId: string;
  conversationId: string;
  userId: string;
  iteration: number | null;
  phase: string;
  toolName: string | null;
  payload: string | null;
  durationMs: number | null;
  createdAt: string;
}

/** POST /api/agent/intent/classify 响应 */
export interface IntentClassifyResponse {
  code: number;
  intent: string;
  source: string;
  needsTools: boolean;
  durationMs: number;
  message: string;
}

/**
 * 服务端模式说明，对应 GET /api/agent/mode。
 */
export interface TokenResponse {
  code: number;
  accessToken: string;
  refreshToken?: string | null;
  tokenType: string;
  userId: string;
  role: string;
  expiresInSeconds: number;
  refreshExpiresInSeconds: number;
  sessionId?: string;
  refreshTokenInCookie: boolean;
}

export interface AgentModeResponse {
  code: number;
  thinkMode: boolean;
  description: string;
}

/** 主界面页签标识 */
export type TabId = 'chat' | 'knowledge' | 'workorder' | 'admin';
