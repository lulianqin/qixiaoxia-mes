import request from '@/utils/request'

export function listRouteProcess(query: any) { return request({ url: '/mes/pro/routeprocess/list', method: 'get', params: query }) }
export function listRouteProcessByRouteId(routeId: any) { return request({ url: '/mes/pro/routeprocess/listByRouteId/' + routeId, method: 'get' }) }
export function getRouteProcess(recordId: any) { return request({ url: '/mes/pro/routeprocess/' + recordId, method: 'get' }) }
export function addRouteProcess(data: any) { return request({ url: '/mes/pro/routeprocess', method: 'post', data: data }) }
export function updateRouteProcess(data: any) { return request({ url: '/mes/pro/routeprocess', method: 'put', data: data }) }
export function delRouteProcess(recordId: any) { return request({ url: '/mes/pro/routeprocess/' + recordId, method: 'delete' }) }
