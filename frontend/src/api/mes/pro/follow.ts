import request from '@/utils/request'

// 跟单任务列表（PC 台账）
export function listFollow(query: any) {
  return request({ url: '/mes/pro/follow/list', method: 'get', params: query })
}

// 我的跟单任务（移动端）
export function listMyFollow(query: any) {
  return request({ url: '/mes/pro/follow/myList', method: 'get', params: query })
}

// 跟单详情（含跟进记录）
export function getFollow(followId: number) {
  return request({ url: '/mes/pro/follow/' + followId, method: 'get' })
}

// 手工新增跟单任务
export function addFollow(data: any) {
  return request({ url: '/mes/pro/follow', method: 'post', data })
}

// 修改跟单任务
export function updateFollow(data: any) {
  return request({ url: '/mes/pro/follow', method: 'put', data })
}

// 删除
export function delFollow(ids: any) {
  return request({ url: '/mes/pro/follow/' + ids, method: 'delete' })
}

// 开始执行
export function startFollow(followId: number) {
  return request({ url: '/mes/pro/follow/start/' + followId, method: 'put' })
}

// 跳过
export function skipFollow(followId: number, reason?: string) {
  return request({ url: '/mes/pro/follow/skip/' + followId, method: 'put', data: { reason } })
}

// 提交跟进记录并完成任务
export function submitFollow(data: any) {
  return request({ url: '/mes/pro/follow/submit', method: 'post', data })
}

// 执行统计
export function followStats(query: any) {
  return request({ url: '/mes/pro/follow/stats', method: 'get', params: query })
}

// 移动端我的任务状态计数（动态 tab）
export function myFollowSummary() {
  return request({ url: '/mes/pro/follow/mySummary', method: 'get' })
}

// ==================== 跟单规则 ====================

export function listFollowRule(query: any) {
  return request({ url: '/mes/pro/follow/rule/list', method: 'get', params: query })
}

export function getFollowRule(ruleId: number) {
  return request({ url: '/mes/pro/follow/rule/' + ruleId, method: 'get' })
}

export function addFollowRule(data: any) {
  return request({ url: '/mes/pro/follow/rule', method: 'post', data })
}

export function updateFollowRule(data: any) {
  return request({ url: '/mes/pro/follow/rule', method: 'put', data })
}

export function delFollowRule(ids: any) {
  return request({ url: '/mes/pro/follow/rule/' + ids, method: 'delete' })
}
