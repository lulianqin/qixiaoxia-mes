package com.ruoyi.system.domain.mes.pro;

import java.util.ArrayList;
import java.util.List;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 报工报表模板对象 qxx_pro_report_template
 *
 * @author qixiaoxia
 */
public class ProReportTemplate extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long templateId;
    private Long factoryId;
    @Excel(name = "模板编码")
    private String templateCode;
    @Excel(name = "模板名称")
    private String templateName;
    /** 绑定工序ID（空=全部工序） */
    private Long processId;
    private String processName;
    /** 报表类型：PRINT_DAILY / BAG_DAILY / ORDER_SUMMARY */
    private String reportType;
    private String description;
    private String enableFlag;

    /** 模板列配置 */
    private List<ProReportTemplateColumn> columns = new ArrayList<>();

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }
    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }
    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public Long getProcessId() { return processId; }
    public void setProcessId(Long processId) { this.processId = processId; }
    public String getProcessName() { return processName; }
    public void setProcessName(String processName) { this.processName = processName; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String enableFlag) { this.enableFlag = enableFlag; }
    public List<ProReportTemplateColumn> getColumns() { return columns; }
    public void setColumns(List<ProReportTemplateColumn> columns) { this.columns = columns; }
}
