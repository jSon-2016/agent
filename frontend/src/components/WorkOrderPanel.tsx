/**
 * 工单测试面板：绕过 LLM 直接调用工单提交 API。
 */
import { useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AppSettings } from '../types';
import { hasJwt } from '../utils/auth';

interface Props {
  settings: AppSettings;
}

export function WorkOrderPanel({ settings }: Props) {
  const [orderId, setOrderId] = useState('ORD-2024-001');
  const [reason, setReason] = useState('商品有瑕疵，申请退款');
  const [result, setResult] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  /** 提交售后工单，需 VIP/ADMIN */
  const submit = async () => {
    if (!hasJwt(settings)) {
      setResult('请先 JWT 登录');
      return;
    }
    if (!settings.userId.trim()) {
      setResult('请选择用户');
      return;
    }
    if (settings.userId === 'user1') {
      setResult('普通用户 USER 无权创建工单，请切换为 vip01');
      return;
    }
    setLoading(true);
    setResult(null);
    try {
      const res = await api.submitWorkOrder(settings, {
        orderId: orderId.trim(),
        reason: reason.trim(),
      });
      setResult(res.data);
    } catch (e) {
      setResult(e instanceof ApiError ? e.message : '提交失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="panel">
      <p className="panel-desc">
        绕过 LLM，直接调用工单提交接口（需 VIP/ADMIN）。同一用户同一订单仅可成功提交一次。
      </p>
      <div className="form-grid">
        <label>
          订单号
          <input value={orderId} onChange={(e) => setOrderId(e.target.value)} />
        </label>
        <label>
          原因
          <textarea rows={3} value={reason} onChange={(e) => setReason(e.target.value)} />
        </label>
      </div>
      <button type="button" className="btn primary" onClick={submit} disabled={loading}>
        {loading ? '提交中…' : '提交工单'}
      </button>
      {result && (
        <section className="result-block">
          <h3>结果</h3>
          <pre>{result}</pre>
        </section>
      )}
    </div>
  );
}
