import type { AppSettings } from '../types';

/** 是否已登录（有 Access Token） */
export function hasJwt(settings: AppSettings): boolean {
  return !!settings.accessToken?.trim();
}

/** 是否为 ADMIN（JWT 角色或 userId 前缀 admin） */
export function isAdmin(settings: AppSettings): boolean {
  return settings.role === 'ADMIN' || settings.userId.startsWith('admin');
}
