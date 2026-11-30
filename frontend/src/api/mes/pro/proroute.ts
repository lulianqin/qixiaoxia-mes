import request from '@/utils/request'

export function listRoute(query: any) { return request({ url: '/mes/pro/proroute/list', method: 'get', params: query }) }
export function getRoute(routeId: any) { return request({ url: '/mes/pro/proroute/' + routeId, method: 'get' }) }
export function addRoute(data: any) { return request({ url: '/mes/pro/proroute', method: 'post', data: data }) }
export interface ProRouteCopyPayload {
  sourceRouteId: number
  routeCode: string
  routeName: string
  remark?: string
}
export function copyRoute(data: ProRouteCopyPayload) { return request({ url: '/mes/pro/proroute/copy', method: 'post', data: data }) }
export function updateRoute(data: any) { return request({ url: '/mes/pro/proroute', method: 'put', data: data }) }
export function delRoute(routeId: any) { return request({ url: '/mes/pro/proroute/' + routeId, method: 'delete' }) }
