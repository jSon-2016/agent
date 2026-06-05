/**
 * 知识库检索面板：直连 RAG 接口，不经过大模型。
 */
import { useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AppSettings, KnowledgeHit } from '../types';
import { isAdmin, hasJwt } from '../utils/auth';

interface Props {
  settings: AppSettings;
}

export function KnowledgePanel({ settings }: Props) {
  const [query, setQuery] = useState('');
  const [mode, setMode] = useState<'hybrid' | 'keyword' | 'vector'>('hybrid');
  const [hits, setHits] = useState<KnowledgeHit[]>([]);
  const [content, setContent] = useState('');
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  /** 调用 GET /api/agent/knowledge/search */
  const search = async () => {
    const q = query.trim();
    if (!q) return;
    setLoading(true);
    setMessage(null);
    try {
      const res = await api.searchKnowledge(settings, q, mode);
      setHits(res.hits);
      setContent(res.content);
      if (!res.hits.length) {
        setMessage('未命中知识库条目');
      }
    } catch (e) {
      setHits([]);
      setContent('');
      setMessage(e instanceof ApiError ? e.message : '检索失败');
    } finally {
      setLoading(false);
    }
  };

  /** 热加载 knowledge.txt（需 admin 用户） */
  const reload = async () => {
    if (!hasJwt(settings)) {
      setMessage('请先 JWT 登录');
      return;
    }
    if (!isAdmin(settings)) {
      setMessage('需要 ADMIN 用户（admin01）并已 JWT 登录');
      return;
    }
    setLoading(true);
    setMessage(null);
    try {
      const res = await api.reloadKnowledge(settings);
      setMessage(res.content || '知识库已重新加载');
    } catch (e) {
      setMessage(e instanceof ApiError ? e.message : '重载失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="panel">
      <p className="panel-desc">
        直连 RAG 检索（不经过大模型）。默认 hybrid（关键词 + 向量）。
      </p>
      <div className="form-row">
        <select value={mode} onChange={(e) => setMode(e.target.value as typeof mode)} aria-label="检索模式">
          <option value="hybrid">hybrid</option>
          <option value="keyword">keyword</option>
          <option value="vector">vector</option>
        </select>
        <input
          type="text"
          placeholder="例如：退货政策、发快递"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && search()}
        />
        <button type="button" className="btn primary" onClick={search} disabled={loading}>
          检索
        </button>
        <button type="button" className="btn ghost" onClick={reload} disabled={loading}>
          重载知识库
        </button>
      </div>
      {message && <div className="info-banner">{message}</div>}
      {content && (
        <section className="result-block">
          <h3>合并内容</h3>
          <pre>{content}</pre>
        </section>
      )}
      {hits.length > 0 && (
        <section className="result-block">
          <h3>命中 {hits.length} 条</h3>
          <ul className="hit-list">
            {hits.map((h, i) => (
              <li key={i}>
                <strong>{h.keywords}</strong>
                <p>{h.content}</p>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
