package com.ruoyi.system.domain.mes.pro;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 报工报表模板列对象 qxx_pro_report_template_column
 *
 * @author qixiaoxia
 */
public class ProReportTemplateColumn extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long columnId;
    private Long factoryId;
    private Long templateId;
    /** 内置字段KEY 或 ext:参数名 */
    private String columnKey;
    private String columnLabel;
    /** FIELD-内置字段 / EXT-扩展属性 */
    private String columnType;
    private String extParamName;
    /** SUM-汇总求和 / NONE-不汇总 */
    private String summaryType;
    private String align;
    private Integer width;
    private Integer sortOrder;
    private String visibleFlag;

    public Long getColumnId() { return columnId; }
    public void setColumnId(Long columnId) { this.columnId = columnId; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }
    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }
    public String getColumnKey() { return columnKey; }
    public void setColumnKey(String columnKey) { this.columnKey = columnKey; }
    public String getColumnLabel() { return columnLabel; }
    public void setColumnLabel(String columnLabel) { this.columnLabel = columnLabel; }
    public String getColumnType() { return columnType; }
    public void setColumnType(String columnType) { this.columnType = columnType; }
    public String getExtParamName() { return extParamName; }
    public void setExtParamName(String extParamName) { this.extParamName = extParamName; }
    public String getSummaryType() { return summaryType; }
    public void setSummaryType(String summaryType) { this.summaryType = summaryType; }
    public String getAlign() { return align; }
    public void setAlign(String align) { this.align = align; }
    public Integer getWidth() { return width; }
    public void setWidth(Integer width) { this.width = width; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getVisibleFlag() { return visibleFlag; }
    public void setVisibleFlag(String visibleFlag) { this.visibleFlag = visibleFlag; }
}
