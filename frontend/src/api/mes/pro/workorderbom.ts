import request from '@/utils/request'

export function listWorkorderBom(query: any) { return request({ url: '/mes/pro/workorderbom/list', method: 'get', params: query }) }
export function listBomByWorkorderId(workorderId: any) { return request({ url: '/mes/pro/workorderbom/listByWorkorderId/' + workorderId, method: 'get' }) }
export function addWorkorderBom(data: any) { return request({ url: '/mes/pro/workorderbom', method: 'post', data }) }
export function updateWorkorderBom(data: any) { return request({ url: '/mes/pro/workorderbom', method: 'put', data }) }
export function delWorkorderBom(ids: any) { return request({ url: '/mes/pro/workorderbom/' + ids, method: 'delete' }) }
