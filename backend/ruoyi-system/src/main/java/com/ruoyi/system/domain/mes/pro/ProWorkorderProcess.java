package com.ruoyi.system.domain.mes.pro;

import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 工单工艺路线工序快照 qxx_pro_workorder_process
 *
 * <p>新增/编辑工单时允许增删调整工序，快照只影响本工单排产与开单，不改工艺路线主数据。</p>
 *
 * @author qixiaoxia
 * @date 2026-11-17
 */
public class ProWorkorderProcess extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long recordId;
    private Long factoryId;
    private Long workorderId;
    private Long processId;
    private String processCode;
    private String processName;
    private Integer orderNum;
    private String isOutsource;
    /** 是否需要机台(1-需要(默认),0-免机台)：与外协互斥，免机台优先 */
    private String needWorkstation;
    /** 投入单位编码快照 */
    private String inputUnitCode;
    private String inputUnitName;
    /** 产出单位编码快照 */
    private String outputUnitCode;
    private String outputUnitName;
    /** 报工报表模板ID快照 */
    private Long reportTemplateId;
    /** 是否生产末道快照(Y-是,N-否) */
    private String isProductionEnd;
    /** 开单类型：PROCESS-加工 / PURCHASE-采购 / SLITTING-分切 */
    private String docType;
    /** 工序业务类型（读库时由 qxx_pro_process.biz_type 带出）：NORMAL-普通 / SLITTING-分切 */
    private String bizType;
    private Long vendorId;
    private String vendorCode;
    private String vendorName;
    /** 默认机台（开工条件，空则自动匹配） */
    private Long defaultWorkstationId;
    private String defaultWorkstationCode;
    private String defaultWorkstationName;
    /** 默认负责人（开工条件） */
    private Long defaultLeaderId;
    private String defaultLeaderName;
    private String defaultLeaderNick;
    private BigDecimal unitPrice;
    /** 计划数量 */
    private BigDecimal planQty;
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date expectedDate;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long v) { this.recordId = v; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long v) { this.factoryId = v; }
    public Long getWorkorderId() { return workorderId; }
    public void setWorkorderId(Long v) { this.workorderId = v; }
    public Long getProcessId() { return processId; }
    public void setProcessId(Long v) { this.processId = v; }
    public String getProcessCode() { return processCode; }
    public void setProcessCode(String v) { this.processCode = v; }
    public String getProcessName() { return processName; }
    public void setProcessName(String v) { this.processName = v; }
    public Integer getOrderNum() { return orderNum; }
    public void setOrderNum(Integer v) { this.orderNum = v; }
    public String getIsOutsource() { return isOutsource; }
    public void setIsOutsource(String v) { this.isOutsource = v; }
    public String getNeedWorkstation() { return needWorkstation; }
    public void setNeedWorkstation(String v) { this.needWorkstation = v; }
    public String getInputUnitCode() { return inputUnitCode; }
    public void setInputUnitCode(String v) { this.inputUnitCode = v; }
    public String getInputUnitName() { return inputUnitName; }
    public void setInputUnitName(String v) { this.inputUnitName = v; }
    public String getOutputUnitCode() { return outputUnitCode; }
    public void setOutputUnitCode(String v) { this.outputUnitCode = v; }
    public String getOutputUnitName() { return outputUnitName; }
    public void setOutputUnitName(String v) { this.outputUnitName = v; }
    public Long getReportTemplateId() { return reportTemplateId; }
    public void setReportTemplateId(Long v) { this.reportTemplateId = v; }
    public String getIsProductionEnd() { return isProductionEnd; }
    public void setIsProductionEnd(String v) { this.isProductionEnd = v; }
    public String getBizType() { return bizType; }
    public void setBizType(String v) { this.bizType = v; }
    public String getDocType() { return docType; }
    public void setDocType(String v) { this.docType = v; }
    public Long getVendorId() { return vendorId; }
    public void setVendorId(Long v) { this.vendorId = v; }
    public String getVendorCode() { return vendorCode; }
    public void setVendorCode(String v) { this.vendorCode = v; }
    public String getVendorName() { return vendorName; }
    public void setVendorName(String v) { this.vendorName = v; }
    public Long getDefaultWorkstationId() { return defaultWorkstationId; }
    public void setDefaultWorkstationId(Long v) { this.defaultWorkstationId = v; }
    public String getDefaultWorkstationCode() { return defaultWorkstationCode; }
    public void setDefaultWorkstationCode(String v) { this.defaultWorkstationCode = v; }
    public String getDefaultWorkstationName() { return defaultWorkstationName; }
    public void setDefaultWorkstationName(String v) { this.defaultWorkstationName = v; }
    public Long getDefaultLeaderId() { return defaultLeaderId; }
    public void setDefaultLeaderId(Long v) { this.defaultLeaderId = v; }
    public String getDefaultLeaderName() { return defaultLeaderName; }
    public void setDefaultLeaderName(String v) { this.defaultLeaderName = v; }
    public String getDefaultLeaderNick() { return defaultLeaderNick; }
    public void setDefaultLeaderNick(String v) { this.defaultLeaderNick = v; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }
    public BigDecimal getPlanQty() { return planQty; }
    public void setPlanQty(BigDecimal v) { this.planQty = v; }
    public Date getExpectedDate() { return expectedDate; }
    public void setExpectedDate(Date v) { this.expectedDate = v; }
}
