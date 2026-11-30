import request from '@/utils/request'

// 查询生产工序列表
export function listProcess(query: any) {
  return request({
    url: '/mes/pro/process/list',
    method: 'get',
    params: query
  })
}

// 查询所有生产工序（免授权选项，供业务页面下拉选择）
export function listAllProcess() {
  return request({
    url: '/mes/pro/process/options',
    method: 'get'
  })
}

// 查询生产工序详细
export function getProcess(processId: any) {
  return request({
    url: '/mes/pro/process/' + processId,
    method: 'get'
  })
}

// 新增生产工序
export function addProcess(data: any) {
  return request({
    url: '/mes/pro/process',
    method: 'post',
    data: data
  })
}

// 修改生产工序
export function updateProcess(data: any) {
  return request({
    url: '/mes/pro/process',
    method: 'put',
    data: data
  })
}

// 删除生产工序
export function delProcess(processId: any) {
  return request({
    url: '/mes/pro/process/' + processId,
    method: 'delete'
  })
}
