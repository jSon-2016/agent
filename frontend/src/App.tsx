/**
 * 应用根组件：顶栏设置、页签导航与各功能面板。
 */
import { useState } from 'react';
import { ChatPanel } from './components/ChatPanel';
import { KnowledgePanel } from './components/KnowledgePanel';
import { SettingsBar } from './components/SettingsBar';
import { WorkOrderPanel } from './components/WorkOrderPanel';
import { AdminPanel } from './components/AdminPanel';
import { useSettings } from './hooks/useSettings';
import { useAuthSession } from './hooks/useAuthSession';
import { useConversations } from './hooks/useConversations';
import { isAdmin } from './utils/auth';
import type { TabId } from './types';
import './App.css';

/** 主界面页签配置 */
const BASE_TABS: { id: TabId; label: string }[] = [
  { id: 'chat', label: '对话' },
  { id: 'knowledge', label: '知识库' },
  { id: 'workorder', label: '工单' },
  { id: 'admin', label: '调试' },
];

export default function App() {
  const { settings, update } = useSettings();
  const { authNotice, clearAuthNotice, checking } = useAuthSession(settings, update);
  const {
    conversations,
    loading: conversationsLoading,
    createNew,
  } = useConversations(settings, update);
  const [tab, setTab] = useState<TabId>('chat');
  const tabs = isAdmin(settings) ? BASE_TABS : BASE_TABS.filter((t) => t.id !== 'admin');

  // 非 ADMIN 时若停留在调试页，回到对话
  const activeTab = tabs.some((t) => t.id === tab) ? tab : 'chat';

  return (
    <div className="app">
      <SettingsBar
        settings={settings}
        onChange={update}
        authNotice={authNotice}
        authChecking={checking}
        onLoginSuccess={clearAuthNotice}
      />
      {authNotice && (
        <div className="auth-expired-banner" role="alert">
          <span>{authNotice}</span>
          <button type="button" className="btn ghost" onClick={clearAuthNotice}>
            知道了
          </button>
        </div>
      )}
      <nav className="tabs">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            className={activeTab === t.id ? 'active' : ''}
            onClick={() => setTab(t.id)}
          >
            {t.label}
          </button>
        ))}
      </nav>
      <main className="main">
        {activeTab === 'chat' && (
          <ChatPanel
            settings={settings}
            onThinkModeChange={(thinkMode) => update({ thinkMode })}
            onConversationChange={(conversationId) => update({ conversationId })}
            conversations={conversations}
            conversationsLoading={conversationsLoading}
            onCreateConversation={async () => {
              await createNew('新会话');
            }}
          />
        )}
        {activeTab === 'knowledge' && <KnowledgePanel settings={settings} />}
        {activeTab === 'workorder' && <WorkOrderPanel settings={settings} />}
        {activeTab === 'admin' && isAdmin(settings) && <AdminPanel settings={settings} />}
      </main>
      <footer className="footer">
        后端默认 <code>http://localhost:8080</code> · 开发时 Vite 代理{' '}
        <code>/api</code>
      </footer>
    </div>
  );
}
