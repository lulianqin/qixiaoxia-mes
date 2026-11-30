import request from '@/utils/request'

// 查询采购订单头列表
export function listOrder(query: any) {
  return request({
    url: '/mes/pur/order/list',
    method: 'get',
    params: query
  })
}

// 查询采购订单下拉选项（任意登录用户可访问，供入库/退货等页面选择）
export function listOrderOptions(query: any) {
  return request({
    url: '/mes/pur/order/options',
    method: 'get',
    params: query
  })
}

// 查询采购订单头详细
export function getOrder(orderId: any) {
  return request({
    url: '/mes/pur/order/' + orderId,
    method: 'get'
  })
}

// 查询采购订单详情（头+行，详情页/导出用）
export function getOrderDetail(orderId: any) {
  return request({
    url: '/mes/pur/order/detail/' + orderId,
    method: 'get'
  })
}

// 新增采购订单头
export function addOrder(data: any) {
  return request({
    url: '/mes/pur/order',
    method: 'post',
    data: data
  })
}

// 修改采购订单头
export function updateOrder(data: any) {
  return request({
    url: '/mes/pur/order',
    method: 'put',
    data: data
  })
}

// 删除采购订单头
export function delOrder(orderId: any) {
  return request({
    url: '/mes/pur/order/' + orderId,
    method: 'delete'
  })
}

// 审批采购订单（DRAFT -> APPROVED）
export function approveOrder(orderId: any) {
  return request({
    url: '/mes/pur/order/' + orderId + '/approve',
    method: 'post'
  })
}

// 驳回采购订单（APPROVED/ORDERED -> DRAFT，修改后重新审批）
export function rejectOrder(orderId: any, rejectReason: any) {
  return request({
    url: '/mes/pur/order/' + orderId + '/reject',
    method: 'post',
    params: { rejectReason: rejectReason }
  })
}

// 下达采购订单（APPROVED -> ORDERED）
export function orderOrder(orderId: any) {
  return request({
    url: '/mes/pur/order/' + orderId + '/order',
    method: 'post'
  })
}

// 关闭采购订单（RECEIVED -> CLOSED 正常，RECEIVING -> CLOSED 强制关闭）
export function closeOrder(orderId: any, closeReason: any) {
  return request({
    url: '/mes/pur/order/' + orderId + '/close',
    method: 'post',
    params: { closeReason: closeReason }
  })
}

// 取消采购订单（DRAFT/APPROVED/ORDERED -> CANCEL）
export function cancelOrder(orderId: any, cancelReason: any) {
  return request({
    url: '/mes/pur/order/' + orderId + '/cancel',
    method: 'post',
    params: { cancelReason: cancelReason }
  })
}

// 一期：人工改采购单状态（任意状态互转）
export function changePurOrderStatus(data: { orderId: number; targetStatus: string; reason?: string }) {
  return request({ url: '/mes/pur/order/changeStatus', method: 'put', data })
}

// 取消采购订单行（ORDERED/RECEIVING -> CANCEL）
export function cancelLine(lineId: any, cancelReason: any) {
  return request({
    url: '/mes/pur/order/line/' + lineId + '/cancel',
    method: 'post',
    params: { cancelReason: cancelReason }
  })
}

// 终止收货采购订单行（RECEIVING -> CLOSED）
export function terminateLine(lineId: any, closeReason: any) {
  return request({
    url: '/mes/pur/order/line/' + lineId + '/terminate',
    method: 'post',
    params: { closeReason: closeReason }
  })
}
