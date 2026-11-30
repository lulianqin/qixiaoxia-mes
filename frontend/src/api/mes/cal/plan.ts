import request from '@/utils/request'

// 查询排班计划列表
export function listPlan(query: any) {
  return request({
    url: '/mes/cal/plan/list',
    method: 'get',
    params: query
  })
}

// 查询排班计划详细
export function getPlan(planId: any) {
  return request({
    url: '/mes/cal/plan/' + planId,
    method: 'get'
  })
}

// 新增排班计划
export function addPlan(data: any) {
  return request({
    url: '/mes/cal/plan',
    method: 'post',
    data: data
  })
}

// 修改排班计划
export function updatePlan(data: any) {
  return request({
    url: '/mes/cal/plan',
    method: 'put',
    data: data
  })
}

// 删除排班计划
export function delPlan(planId: any) {
  return request({
    url: '/mes/cal/plan/' + planId,
    method: 'delete'
  })
}
