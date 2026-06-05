/** 持久化设备 ID，用于多设备会话区分 */
const DEVICE_ID_KEY = 'agent-device-id';

export function getOrCreateDeviceId(): string {
  try {
    const existing = localStorage.getItem(DEVICE_ID_KEY);
    if (existing?.trim()) {
      return existing.trim();
    }
    const id = crypto.randomUUID();
    localStorage.setItem(DEVICE_ID_KEY, id);
    return id;
  } catch {
    return 'web-client';
  }
}

export function getDeviceName(): string {
  const ua = navigator.userAgent;
  if (ua.includes('Edg/')) return 'Web-Edge';
  if (ua.includes('Chrome/')) return 'Web-Chrome';
  if (ua.includes('Firefox/')) return 'Web-Firefox';
  if (ua.includes('Safari/')) return 'Web-Safari';
  return 'Web-Browser';
}
