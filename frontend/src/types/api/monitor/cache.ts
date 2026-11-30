/** 定时任务信息 */
export interface SysCache {
  /** 缓存名称 */
  cacheName?: string;
  /** 缓存键名 */
  cacheKey?: string;
  /** 缓存内容 */
  cacheValue?: string;
  /** 备注 */
  remark?: string;
}

/** 缓存监控总览（/monitor/cache）：info 为 Redis INFO 解析后的动态键值 */
export interface CacheMonitorInfo {
  /** 命令统计（饼图用） */
  commandStats: Array<{ name: string; value: number }>
  /** 数据库大小(MB) */
  dbSize: number
  /** Redis INFO 明细（redis_version / used_memory_human / connected_clients ...） */
  info: Record<string, any>
  [key: string]: any
}
