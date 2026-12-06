import request from '@/utils/request'

// 报表模板列表
export function listReportTemplate(query: any) {
  return request({ url: '/mes/pro/reportTemplate/list', method: 'get', params: query })
}

// 启用模板下拉（报工报表页），可按报表类型过滤
export function getReportTemplateOptions(reportType?: string) {
  return request({
    url: '/mes/pro/reportTemplate/options',
    method: 'get',
    params: reportType ? { reportType } : {}
  })
}

// 模板详情（含列配置）
export function getReportTemplate(templateId: number | string) {
  return request({ url: '/mes/pro/reportTemplate/' + templateId, method: 'get' })
}

// 新增模板
export function addReportTemplate(data: any) {
  return request({ url: '/mes/pro/reportTemplate', method: 'post', data })
}

// 修改模板
export function updateReportTemplate(data: any) {
  return request({ url: '/mes/pro/reportTemplate', method: 'put', data })
}

// 删除模板
export function delReportTemplate(templateIds: any) {
  return request({ url: '/mes/pro/reportTemplate/' + templateIds, method: 'delete' })
}
