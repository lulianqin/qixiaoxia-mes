import request from '@/utils/request'
import { download } from '@/utils/request'

// 报表数据：PRINT_DAILY 印刷日报 / BAG_DAILY 制袋日报 / ORDER_SUMMARY 总表
export function getFeedbackReportData(params: any) {
  return request({ url: '/mes/pro/feedbackReport/data', method: 'get', params })
}

// 导出 Excel（按模板列 + 自动追加扩展属性列）
export function exportFeedbackReport(params: any, filename: string) {
  return download('/mes/pro/feedbackReport/export', params, filename)
}
