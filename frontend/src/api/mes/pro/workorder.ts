import request from '@/utils/request'

export function listWorkorder(query: any) { return request({ url: '/mes/pro/workorder/list', method: 'get', params: query }) }
export function listAllWorkorder() { return request({ url: '/mes/pro/workorder/listAll', method: 'get' }) }
export function getWorkorder(workorderId: any) { return request({ url: '/mes/pro/workorder/' + workorderId, method: 'get' }) }
// 工单外协发料信息（外协工序+默认厂商+BOM发料行+产品本身，PC外协发货弹窗联动用）
export function getOutsourceInfo(workorderCode: string) { return request({ url: '/mes/pro/workorder/outsourceInfo', method: 'get', params: { workorderCode } }) }
// 工单工艺路线全部工序（含厂内/外协、BOM、扩展属性模板、已有加工单），新增加工单入口用
export function getWorkorderProcessInfo(workorderId: number) { return request({ url: '/mes/pro/workorder/processInfo/' + workorderId, method: 'get' }) }
// 获取工单详情（含BOM和工序参数，合并返回）
export function getWorkorderDetail(workorderId: any) { return request({ url: '/mes/pro/workorder/detail/' + workorderId, method: 'get' }) }
export function addWorkorder(data: any) { return request({ url: '/mes/pro/workorder', method: 'post', data }) }
// 新增工单（含BOM和工序参数）
export function createWorkorderWithBom(data: any) { return request({ url: '/mes/pro/workorder/createWithBom', method: 'post', data }) }
export function updateWorkorder(data: any) { return request({ url: '/mes/pro/workorder', method: 'put', data }) }
// 修改工单（含BOM和工序参数）
export function updateWorkorderWithBom(data: any) { return request({ url: '/mes/pro/workorder/updateWithBom', method: 'put', data }) }
export function delWorkorder(ids: any) { return request({ url: '/mes/pro/workorder/' + ids, method: 'delete' }) }
// 物料齐套检查（仅查询，不执行开工）
export function checkWorkorderMaterial(workorderId: any) { return request({ url: '/mes/pro/workorder/checkMaterial/' + workorderId, method: 'get' }) }
// 开工前检查 + 自动生成领料单 + 开工（四步流程）
// 排产检查FAIL时，有 mes:pro:workorder:override 权限可传 force=true 豁免开工（需填 reason）
export function startWorkorderWithCheck(workorderId: any, force = false, reason = '') {
  return request({ url: '/mes/pro/workorder/startWithCheck/' + workorderId, method: 'put', params: { force, reason } })
}
// 偏离检测：比较提交的BOM/参数与路线标准，返回偏离明细（后端权威判定）
export function checkDeviation(data: any) { return request({ url: '/mes/pro/workorder/checkDeviation', method: 'post', data }) }
// 取消工单：PREPARE/PRODUCING → CANCEL（需填写取消原因，级联关闭加工单/取消采购单）
export function cancelWorkorder(workorderId: any, reason: string) {
  return request({ url: '/mes/pro/workorder/cancel/' + workorderId, method: 'put', params: { reason } })
}
// 工单看板：工单头 + 工序任务 + 关联单据（报工/检验/外协/领料/收料/入库）汇总与明细
export function getWorkorderBoard(workorderId: any) { return request({ url: '/mes/pro/workorder/board/' + workorderId, method: 'get' }) }
// 工序看板：工序任务 + 关联单据（报工/检验/外协/领料）汇总与明细
export function getProcessBoard(taskId: any) { return request({ url: '/mes/pro/workorder/board/process/' + taskId, method: 'get' }) }

// 生成生产流转单：自动带出订单/工单字段 + 生成 -sN 生产编号，人工补全字段覆盖
export function generateFlowSheet(data: any) { return request({ url: '/mes/pro/workorder/flowSheet/generate', method: 'post', data }) }

// 生产流转单预览数据（工单通用字段 + 分类生产属性，只读）
export function getFlowSheet(workorderId: any) { return request({ url: '/mes/pro/workorder/flowSheet/' + workorderId, method: 'get' }) }

// 导出生产流转单（Excel 套打，可带前端生成的二维码 dataURL）
export function exportFlowSheet(workorderId: any, qrDataUrl?: any) {
  return request({ url: '/mes/pro/workorder/flowSheet/export/' + workorderId, method: 'post', data: { qrDataUrl }, responseType: 'blob' })
}

// 保存生产流转单（独立权限 mes:pro:workorder:flowSheetSave，底层复用编辑工单逻辑）
export function saveFlowSheet(workorderId: number, data: any) {
  return request({ url: '/mes/pro/workorder/flowSheet/save/' + workorderId, method: 'put', data })
}
