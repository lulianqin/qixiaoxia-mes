import request from '@/utils/request'

// 外协单列表
export function listOutsource(query: any) {
  return request({ url: '/mes/wm/outsource/list', method: 'get', params: query })
}

// 外协单详情（含发料行+收货行）
export function getOutsource(orderId: number) {
  return request({ url: '/mes/wm/outsource/' + orderId, method: 'get' })
}

// 创建外协发货单（发料扣库存+流转卡OUTSOURCING）
export function createOutsource(data: any) {
  return request({ url: '/mes/wm/outsource/create', method: 'post', data })
}

// 删除草稿外协单（仅 DRAFT 状态，未扣库存，级联删发料行）
export function delOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}`, method: 'delete' })
}

// 执行发料（草稿 DRAFT → 已发料 ISSUED，扣库存）
export function executeOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/execute`, method: 'post' })
}

// 批量执行发料（逐张草稿单扣库存发料，单条失败不影响其他单）
export function batchExecuteOutsource(orderIds: number[]) {
  return request({ url: '/mes/wm/outsource/batchExecute', method: 'post', data: orderIds })
}

// 厂商签收（ISSUED → VENDOR_RCVD；厂商本人或内部代操作）
export function vendorReceiveOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/vendorReceive`, method: 'post' })
}

// 厂商录加工结果（厂商本人或内部代操作）
export function recordOutsourceResult(orderId: number, data: any[]) {
  return request({ url: `/mes/wm/outsource/${orderId}/result`, method: 'post', data })
}

// 厂商手动完成（PROCESSING → FINISHED；厂商本人或内部代操作）
export function completeOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/complete`, method: 'post' })
}

// 厂商发货回厂（FINISHED → SHIPPED；厂商本人或内部代操作）
export function shipOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/ship`, method: 'post' })
}

// 我方收货（入库+建报工+推进流转卡）
export function receiveOutsource(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/receive`, method: 'post' })
}

// 批量收货（逐单入库收货，单条失败不影响其他单）
export function batchReceiveOutsource(orderIds: number[]) {
  return request({ url: '/mes/wm/outsource/batchReceive', method: 'post', data: orderIds })
}

// 一期：人工改加工单状态（任意状态互转）
export function changeOutsourceStatus(data: { orderId: number; status: string; remark?: string }) {
  return request({ url: '/mes/wm/outsource/changeStatus', method: 'put', data })
}

// 取消加工单（非终态 → 已关闭，需填写取消原因）
export function cancelOutsource(orderId: number, reason: string) {
  return request({ url: `/mes/wm/outsource/${orderId}/cancel`, method: 'post', params: { reason } })
}

// 导出加工单（Excel 套打）
export function exportOutsource(orderId: number) {
  return request({ url: '/mes/wm/outsource/export/' + orderId, method: 'post', responseType: 'blob' })
}

// 加工单工序行（多工序合并一张单）
export function getProcessLines(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/processLines`, method: 'get' })
}

// 按工序录加工结果：lines=本次产出（收货入库口径），processResults=各工序完成数量（仅进度）
export function recordOutsourceProcessResult(orderId: number, data: { lines: any[]; processResults: any[] }) {
  return request({ url: `/mes/wm/outsource/${orderId}/processResult`, method: 'post', data })
}

export function saveProcessLines(orderId: number, lines: any[]) {
  return request({ url: `/mes/wm/outsource/${orderId}/processLines`, method: 'put', data: lines })
}

// 发料明细默认值：执行发料前补录用，默认按工单 工序BOM + 产品BOM + 产品本身 生成
export function getIssueDefaults(orderId: number) {
  return request({ url: `/mes/wm/outsource/${orderId}/issueDefaults`, method: 'get' })
}

// 保存草稿单发料明细（仅 DRAFT 状态）
export function saveIssueLines(orderId: number, lines: any[]) {
  return request({ url: `/mes/wm/outsource/${orderId}/issueLines`, method: 'put', data: lines })
}
