/**
 * ADMIN 调试面板：RAG 评测、意图试分类与 Agent Trace 查询。
 */
import { useEffect, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AgentTraceRecord, AppSettings, IntentClassifyResponse, RagEvalReport } from '../types';
import { hasJwt } from '../utils/auth';

function parseIntentPayload(payload: string | null): {
  intent?: string;
  source?: string;
  needsTools?: boolean;
} | null {
  if (!payload) return null;
  try {
    const o = JSON.parse(payload) as Record<string, unknown>;
    return {
      intent: typeof o.intent === 'string' ? o.intent : undefined,
      source: typeof o.source === 'string' ? o.source : undefined,
      needsTools: typeof o.needsTools === 'boolean' ? o.needsTools : undefined,
    };
  } catch {
    return null;
  }
}

interface Props {
  settings: AppSettings;
}

export function AdminPanel({ settings }: Props) {
  const defaultConvId = settings.conversationId ?? '';

  const [evalReport, setEvalReport] = useState<RagEvalReport | null>(null);
  const [evalLoading, setEvalLoading] = useState(false);
  const [evalMsg, setEvalMsg] = useState<string | null>(null);

  const [intentInput, setIntentInput] = useState('退货政策是什么？');
  const [intentResult, setIntentResult] = useState<IntentClassifyResponse | null>(null);
  const [intentLoading, setIntentLoading] = useState(false);
  const [intentMsg, setIntentMsg] = useState<string | null>(null);

  const [conversationId, setConversationId] = useState(defaultConvId);
  const [traceId, setTraceId] = useState('');
  const [traceRows, setTraceRows] = useState<AgentTraceRecord[]>([]);
  const [traceLoading, setTraceLoading] = useState(false);
  const [traceMsg, setTraceMsg] = useState<string | null>(null);

  useEffect(() => {
    if (settings.conversationId) {
      setConversationId(settings.conversationId);
    }
  }, [settings.conversationId]);

  const runEval = async () => {
    if (!hasJwt(settings)) {
      setEvalMsg('请先 JWT 登录');
      return;
    }
    setEvalLoading(true);
    setEvalMsg(null);
    try {
      const report = await api.evalKnowledge(settings);
      setEvalReport(report);
      if (!report.vectorAvailable) {
        setEvalMsg(
          report.vectorUnavailableReason
            ? `DashVector 不可用：${report.vectorUnavailableReason}`
            : 'DashVector 未配置，vector 模式命中率可能为 0'
        );
      }
    } catch (e) {
      setEvalReport(null);
      setEvalMsg(e instanceof ApiError ? e.message : '评测失败');
    } finally {
      setEvalLoading(false);
    }
  };

  const queryTrace = async () => {
    if (!hasJwt(settings)) {
      setTraceMsg('请先 JWT 登录');
      return;
    }
    const conv = conversationId.trim();
    const tid = traceId.trim();
    if (!conv && !tid) {
      setTraceMsg('请填写 conversationId 或 traceId');
      return;
    }
    setTraceLoading(true);
    setTraceMsg(null);
    try {
      const rows = await api.getTrace(settings, {
        conversationId: conv || undefined,
        traceId: tid || undefined,
      });
      setTraceRows(rows);
      if (!rows.length) {
        setTraceMsg('无记录（请确认已开启 agent.trace.db-enabled 且有过对话）');
      }
    } catch (e) {
      setTraceRows([]);
      setTraceMsg(e instanceof ApiError ? e.message : '查询失败');
    } finally {
      setTraceLoading(false);
    }
  };

  const useCurrentSession = () => {
    setConversationId(settings.conversationId ?? '');
    setTraceId('');
  };

  const runIntentClassify = async () => {
    if (!hasJwt(settings)) {
      setIntentMsg('请先 JWT 登录');
      return;
    }
    const text = intentInput.trim();
    if (!text) {
      setIntentMsg('请输入待分类问题');
      return;
    }
    setIntentLoading(true);
    setIntentMsg(null);
    try {
      const res = await api.classifyIntent(settings, text);
      setIntentResult(res);
    } catch (e) {
      setIntentResult(null);
      setIntentMsg(e instanceof ApiError ? e.message : '分类失败');
    } finally {
      setIntentLoading(false);
    }
  };

  return (
    <div className="panel admin-panel">
      <p className="panel-desc">
        运维调试（需 ADMIN + JWT）。RAG 评测、意图试分类、Trace 查询（需{' '}
        <code>agent.trace.db-enabled=true</code>）；对话后 Trace 含 <code>INTENT</code> 阶段。
      </p>

      <section className="admin-section">
        <div className="admin-section-head">
          <h2>RAG 评测</h2>
          <button type="button" className="btn primary" onClick={runEval} disabled={evalLoading}>
            {evalLoading ? '评测中…' : '运行评测'}
          </button>
        </div>
        {evalMsg && <div className="info-banner">{evalMsg}</div>}
        {evalReport && (
          <>
            <div className="eval-summary">
              {evalReport.modes.map((m) => (
                <div key={m.mode} className="eval-card">
                  <span className="eval-mode">{m.mode}</span>
                  <span className="eval-rate">{m.hitRate.toFixed(0)}%</span>
                  <span className="eval-detail">
                    {m.hits}/{m.total} 命中
                  </span>
                </div>
              ))}
            </div>
            {evalReport.modes.map((m) => (
              <details key={m.mode} className="eval-details">
                <summary>
                  {m.mode} 明细（{m.hits}/{m.total}）
                </summary>
                <table className="eval-table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>问题</th>
                      <th>命中</th>
                      <th>Top 内容</th>
                    </tr>
                  </thead>
                  <tbody>
                    {m.cases.map((c) => (
                      <tr key={c.id} className={c.hit ? 'hit-ok' : 'hit-miss'}>
                        <td>{c.id}</td>
                        <td>{c.question}</td>
                        <td>{c.hit ? '✓' : '✗'}</td>
                        <td className="top-content">{c.topContent || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </details>
            ))}
          </>
        )}
      </section>

      <section className="admin-section">
        <div className="admin-section-head">
          <h2>意图分类试跑</h2>
          <button type="button" className="btn primary" onClick={runIntentClassify} disabled={intentLoading}>
            {intentLoading ? '分类中…' : '试分类'}
          </button>
        </div>
        <div className="form-row intent-form">
          <input
            type="text"
            placeholder="输入用户问题，如：帮我查订单 ORD-2024-001"
            value={intentInput}
            onChange={(e) => setIntentInput(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && runIntentClassify()}
            aria-label="意图分类输入"
          />
        </div>
        {intentMsg && <div className="info-banner">{intentMsg}</div>}
        {intentResult && (
          <div className="intent-result">
            <span className={`intent-badge intent-${intentResult.intent.toLowerCase()}`}>
              {intentResult.intent}
            </span>
            <span className="intent-meta">
              来源 {intentResult.source} · needsTools={String(intentResult.needsTools)} ·{' '}
              {intentResult.durationMs}ms
            </span>
            <p className="intent-route">
              {intentResult.needsTools
                ? '路由：查单/工单 → LLM + Tools（或思考模式 PER）'
                : '路由：FAQ → 严格准确 / 知识库快车道'}
            </p>
          </div>
        )}
      </section>

      <section className="admin-section">
        <div className="admin-section-head">
          <h2>Agent Trace</h2>
        </div>
        <div className="form-row trace-form">
          <input
            type="text"
            placeholder="conversationId（UUID）"
            value={conversationId}
            onChange={(e) => setConversationId(e.target.value)}
            aria-label="conversationId"
          />
          <input
            type="text"
            placeholder="traceId（可选，与上二选一）"
            value={traceId}
            onChange={(e) => setTraceId(e.target.value)}
            aria-label="traceId"
          />
          <button type="button" className="btn ghost" onClick={useCurrentSession}>
            当前会话
          </button>
          <button type="button" className="btn primary" onClick={queryTrace} disabled={traceLoading}>
            {traceLoading ? '查询中…' : '查询 Trace'}
          </button>
        </div>
        {traceMsg && <div className="info-banner">{traceMsg}</div>}
        {traceRows.length > 0 && (
          <div className="trace-timeline">
            {traceRows.map((row) => {
              const intentInfo = row.phase === 'INTENT' ? parseIntentPayload(row.payload) : null;
              return (
              <article
                key={row.id}
                className={`trace-item${row.phase === 'INTENT' ? ' trace-item-intent' : ''}`}
              >
                <header>
                  <span className="trace-phase">{row.phase}</span>
                  {intentInfo?.intent && (
                    <span className={`intent-badge intent-${intentInfo.intent.toLowerCase()}`}>
                      {intentInfo.intent}
                    </span>
                  )}
                  {intentInfo?.source && (
                    <span className="trace-intent-source">{intentInfo.source}</span>
                  )}
                  {row.toolName && <span className="trace-tool">{row.toolName}</span>}
                  {row.durationMs != null && <span className="trace-dur">{row.durationMs}ms</span>}
                  <time>{row.createdAt}</time>
                </header>
                <p className="trace-meta">
                  traceId={row.traceId} · iter={row.iteration ?? '—'}
                </p>
                {row.payload && <pre className="trace-payload">{row.payload}</pre>}
              </article>
            );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
