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

// ============ 路线生产属性绑定 ============

/** 查询路线已绑定的生产属性（配置页） */
export function getRouteAttrBind(routeId: any) { return request({ url: '/mes/pro/proroute/attrBind/' + routeId, method: 'get' }) }

/** 全量保存路线生产属性绑定 */
export function saveRouteAttrBind(data: any) { return request({ url: '/mes/pro/proroute/attrBind', method: 'put', data: data }) }

/** 查询路线有效生产属性 schema（未配置回退产品分类） */
export function getRouteProdAttrSchema(routeId: any, productId?: any) {
  return request({ url: '/mes/pro/proroute/prodAttrSchema/' + routeId, method: 'get', params: { productId } })
}
