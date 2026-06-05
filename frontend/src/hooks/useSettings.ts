/**
 * 应用设置 Hook：读写 localStorage，供顶栏与各面板共享。
 */
import { useCallback, useEffect, useState } from 'react';
import type { AppSettings } from '../types';

/** localStorage 键名 */
const STORAGE_KEY = 'agent-app-settings';

/** 首次加载时的默认值 */
const defaults: AppSettings = {
  baseUrl: '',
  userId: 'vip01',
  conversationId: '',
  thinkMode: false,
};

/**
 * 从浏览器本地存储读取设置，解析失败时回退默认值。
 */
export function loadSettings(): AppSettings {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      return { ...defaults, ...JSON.parse(raw) };
    }
  } catch {
    /* 损坏的 JSON 忽略 */
  }
  return { ...defaults };
}

/**
 * 提供响应式 settings 与局部更新方法。
 */
export function useSettings() {
  const [settings, setSettings] = useState<AppSettings>(loadSettings);

  // 任意字段变化时持久化
  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
  }, [settings]);

  /** 合并局部字段更新 */
  const update = useCallback((patch: Partial<AppSettings>) => {
    setSettings((s) => ({ ...s, ...patch }));
  }, []);

  return { settings, update };
}
