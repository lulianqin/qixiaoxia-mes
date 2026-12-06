package com.ruoyi.system.domain.mes.pro;

import java.util.Date;

/**
 * 报工报表查询条件
 *
 * @author qixiaoxia
 */
public class ProFeedbackReportQuery
{
    private Long templateId;
    /** 报表类型：PRINT_DAILY / BAG_DAILY / ORDER_SUMMARY */
    private String reportType;
    /** 兼容旧导出参数：DETAIL / SUMMARY */
    private String viewType;
    private Date beginTime;
    private Date endTime;
    private Long processId;
    private Long workstationId;
    private String workorderCode;
    private String status;
    /** 模糊搜索：报工编码/工单号/产品名称 */
    private String keyword;

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public Long getWorkstationId() { return workstationId; }
    public void setWorkstationId(Long workstationId) { this.workstationId = workstationId; }
    public String getViewType() { return viewType; }
    public void setViewType(String viewType) { this.viewType = viewType; }
    public Date getBeginTime() { return beginTime; }
    public void setBeginTime(Date beginTime) { this.beginTime = beginTime; }
    public Date getEndTime() { return endTime; }
    public void setEndTime(Date endTime) { this.endTime = endTime; }
    public Long getProcessId() { return processId; }
    public void setProcessId(Long processId) { this.processId = processId; }
    public String getWorkorderCode() { return workorderCode; }
    public void setWorkorderCode(String workorderCode) { this.workorderCode = workorderCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
