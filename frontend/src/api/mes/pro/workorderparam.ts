import request from '@/utils/request'

export function listWorkorderParam(query: any) { return request({ url: '/mes/pro/workorderparam/list', method: 'get', params: query }) }
export function listParamByWorkorderId(workorderId: any) { return request({ url: '/mes/pro/workorderparam/listByWorkorderId/' + workorderId, method: 'get' }) }
export function addWorkorderParam(data: any) { return request({ url: '/mes/pro/workorderparam', method: 'post', data }) }
export function updateWorkorderParam(data: any) { return request({ url: '/mes/pro/workorderparam', method: 'put', data }) }
export function delWorkorderParam(ids: any) { return request({ url: '/mes/pro/workorderparam/' + ids, method: 'delete' }) }
