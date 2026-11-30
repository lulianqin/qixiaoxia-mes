import request from '@/utils/request'

// 查询工装夹具清单列表
export function listTool(query: any) {
  return request({
    url: '/mes/tm/tool/list',
    method: 'get',
    params: query
  })
}

// 查询工装夹具清单详细
export function getTool(toolId: any) {
  return request({
    url: '/mes/tm/tool/' + toolId,
    method: 'get'
  })
}

// 新增工装夹具清单
export function addTool(data: any) {
  return request({
    url: '/mes/tm/tool',
    method: 'post',
    data: data
  })
}

// 修改工装夹具清单
export function updateTool(data: any) {
  return request({
    url: '/mes/tm/tool',
    method: 'put',
    data: data
  })
}

// 删除工装夹具清单
export function delTool(toolId: any) {
  return request({
    url: '/mes/tm/tool/' + toolId,
    method: 'delete'
  })
}
