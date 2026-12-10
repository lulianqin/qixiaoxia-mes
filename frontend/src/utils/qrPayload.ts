const PREFIX = 'QXX'
export type QrType = 'CARD' | 'MAT' | 'ROLL' | 'WO' | 'PKG'
const ALL_TYPES: QrType[] = ['CARD', 'MAT', 'ROLL', 'WO', 'PKG']

export function buildQrPayload(type: QrType, code: string): string {
  return `${PREFIX}|${type}|${code}`
}

export function parseQrPayload(raw: string): { type: QrType; code: string } | null {
  if (!raw) return null
  const parts = raw.split('|')
  if (parts.length < 3 || parts[0] !== PREFIX) return null
  if (!ALL_TYPES.includes(parts[1] as QrType)) return null
  const code = parts.slice(2).join('|')
  if (!code) return null
  return { type: parts[1] as QrType, code }
}

export const buildCardPayload = (cardCode: string) => buildQrPayload('CARD', cardCode)

export const buildMatPayload = (batchCode: string) => buildQrPayload('MAT', batchCode)

/** 移动端 H5 页面地址前缀（生产 Nginx 挂在 /app/，可用 VITE_APP_MOBILE_BASE 覆盖） */
function mobileBase(): string {
  const custom = import.meta.env.VITE_APP_MOBILE_BASE as string | undefined
  if (custom) return custom
  return window.location.origin + '/app/'
}

/**
 * 生成扫码可直达的移动端页面 URL。
 * 二维码编码 URL 后，手机系统相机/微信扫一扫可直接打开页面，
 * 不再依赖页面内调起摄像头（HTTP 非安全上下文禁止开相机）。
 */
export function buildAppPageUrl(
  path: string,
  query: Record<string, string | number | null | undefined> = {}
): string {
  const qs = Object.entries(query)
    .filter(([, v]) => v !== null && v !== undefined && String(v) !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`)
    .join('&')
  return `${mobileBase()}#/${path.replace(/^\//, '')}${qs ? '?' + qs : ''}`
}

/** 流转卡码：扫码直达移动端报工页（按卡号定位当前工序） */
export const buildCardUrl = (cardCode: string) =>
  buildAppPageUrl('pages/mes/pro/report', { cardCode })

/** 工单码：扫码直达移动端报工页（按工单号加载可报工序） */
export const buildWorkorderUrl = (workorderCode: string) =>
  buildAppPageUrl('pages/mes/pro/report', { workorderCode })

/** 工序任务码：扫码直达移动端报工页并自动选中该工序 */
export const buildTaskUrl = (workorderCode: string, taskId: string | number) =>
  buildAppPageUrl('pages/mes/pro/report', { workorderCode, taskId })

