package com.ruoyi.system.domain.mes.pro;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 生产工单对象 qxx_pro_workorder
 *
 * @author qixiaoxia
 * @date 2026-06-18
 */
public class ProWorkorder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long workorderId;
    @Excel(name = "工厂ID") private Long factoryId;
    @Excel(name = "工单编码") private String workorderCode;
    @Excel(name = "工单名称") private String workorderName;
    @Excel(name = "工单类型") private String workorderType;
    @Excel(name = "来源类型") private String orderSource;
    @Excel(name = "来源单据编码") private String sourceCode;
    @Excel(name = "销售订单行ID") private Long salesOrderLineId;
    @Excel(name = "产品ID") private Long productId;
    @Excel(name = "产品编码") private String productCode;
    @Excel(name = "产品名称") private String productName;
    @Excel(name = "产品规格") private String productSpc;
    @Excel(name = "路线产品ID") private Long routeProductId;
    @Excel(name = "工单负责人ID") private Long ownerId;
    @Excel(name = "工单负责人") private String ownerName;
    /** 数据权限-仅本人：当前用户ID（非DB字段） */
    private transient Long selfUserId;
    /** 数据权限-仅本人：当前用户名（非DB字段） */
    private transient String selfUsername;
    /** 工艺路线名称（非DB字段，列表/详情回填，作为产品线展示） */
    private String routeName;
    @Excel(name = "主单位编码") private String unitOfMeasure;
    @Excel(name = "主单位名称") private String unitName;
    @Excel(name = "计划生产数量") private BigDecimal quantity;
    @Excel(name = "已生产数量") private BigDecimal quantityProduced;
    @Excel(name = "调整数量") private BigDecimal quantityChanged;
    @Excel(name = "已排产数量") private BigDecimal quantityScheduled;
    @Excel(name = "客户ID") private Long clientId;
    @Excel(name = "客户编码") private String clientCode;
    @Excel(name = "客户名称") private String clientName;
    @Excel(name = "客户订单号") private String clientOrderCode;
    @Excel(name = "产品尺寸") private String productSize;
    @Excel(name = "印刷要求") private String printingReq;
    @Excel(name = "工艺要求") private String craftReq;
    @Excel(name = "绳料规格") private String ropeSpec;
    @Excel(name = "包装要求") private String packageReq;
    @Excel(name = "发货要求") private String shippingReq;
    /** 扩展属性(扁平JSON {attrCode:value}),从销售明细继承的分类动态属性；订单业务字段仍用上方平铺列(见设计文档12.2) */
    private Map<String, Object> lineAttrs;
    @Excel(name = "订单类型") private String orderType;
    @Excel(name = "外协供应商ID") private Long vendorId;
    @Excel(name = "外协供应商编码") private String vendorCode;
    @Excel(name = "外协供应商名称") private String vendorName;
    @Excel(name = "外协工厂ID") private Long outsourceFactoryId;
    @Excel(name = "批次号") private String batchCode;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "需求日期", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date requestDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date cancelDate;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date finishDate;
    @Excel(name = "工单状态") private String status;

    // ---- 生产流转单字段（一期新增，点击【生成流转单】时补齐） ----
    @Excel(name = "标题") private String title;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "制单日期", width = 30, dateFormat = "yyyy-MM-dd")
    private Date billDate;
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "下单日期", width = 30, dateFormat = "yyyy-MM-dd")
    private Date orderDate;
    @Excel(name = "生产编号") private String productionNo;
    @Excel(name = "订单数量") private BigDecimal orderQty;
    @Excel(name = "口部提袋") private String bagMouth;
    @Excel(name = "底板") private String bottomBoard;
    @Excel(name = "订单材质") private String material;
    @Excel(name = "订单材质克重") private BigDecimal materialGram;
    @Excel(name = "订单门幅") private String rollWidth;
    @Excel(name = "损耗比率") private BigDecimal lossRate;
    @Excel(name = "订单重量") private BigDecimal orderWeight;
    @Excel(name = "版辊周长") private BigDecimal plateCircumference;
    @Excel(name = "工艺流程") private String processFlow;
    @Excel(name = "产品图片") private String productImage;
    @Excel(name = "业务员") private String salesperson;

    /** SKU变体创建标志（非DB字段，仅API传输用） */
    private Boolean createSkuVariant;
    /** BOM调整原因（非DB字段，仅编辑工单时传参用） */
    private String bomChangeReason;
    /** SKU变体编码（createSkuVariant=true时必填） */
    private String skuCode;
    /** SKU变体名称（createSkuVariant=true时必填） */
    private String skuName;

    /** 状态多值查询（非DB字段，status IN 过滤用） */
    private List<String> statusList;
    /** 已生产量下限（非DB字段，quantity_produced >= 过滤用） */
    private BigDecimal quantityProducedMin;
    /** 已入库量（非DB字段，由 Mapper 子查询填充，前端可读） */
    private BigDecimal quantityRecpt;
    /** 逾期天数（非DB字段）：需求日期早于今天且工单未完成时为正，否则为 null */
    private Integer overdueDays;

    // ---- 在制进度（非DB字段，includeProgress=true 时由 Service 批量回填） ----
    /** 完成率 0-100 */
    private Integer completionRate;
    /** 当前阶段：PRODUCING(生产中) / PENDING(待开工) / UNSCHEDULED(未排产) / PENDING_COMPLETE(待完工)；终态工单为 null */
    private String currentStage;
    /** 当前工序名（按路线顺序第一道仍有剩余数量的工序）；终态/未排产为 null */
    private String currentProcessName;
    /** 移动端首页：当前工单剩余待处理工序数（非DB字段） */
    private Integer pendingTaskCount;
    /** 移动端首页：当前工序任务ID（非DB字段） */
    private Long currentTaskId;
    /** 移动端首页：当前工序可操作按钮标识（非DB字段） */
    private String actionKey;
    /** 移动端首页：当前工序可操作按钮文字（非DB字段） */
    private String actionLabel;
    /** 移动端首页：当前工序可操作按钮所需权限（非DB字段） */
    private String actionPerm;
    /** 移动端首页：当前工序关联的外协单ID（非DB字段） */
    private Long actionOutsourceOrderId;
    /** 计划完工时间（未终态任务 MAX(end_time)） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date planEndTime;
    /** 按标准工时 + 工作日历估算的预计完工时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date estimatedEndTime;
    /** 剩余标准工时（分钟） */
    private Long remainingMinutes;
    /** 是否按期：estimatedEndTime <= planEndTime；无计划/未排产为 null */
    private Boolean onTime;
    /** 工序步骤点（完成率步骤圈用），includeProgress=true 时填充 */
    private List<com.ruoyi.system.domain.mes.pro.vo.ProTaskProgressStep> steps;

    public Long getWorkorderId() { return workorderId; }
    public void setWorkorderId(Long v) { this.workorderId = v; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long v) { this.factoryId = v; }
    public String getWorkorderCode() { return workorderCode; }
    public void setWorkorderCode(String v) { this.workorderCode = v; }
    public String getWorkorderName() { return workorderName; }
    public void setWorkorderName(String v) { this.workorderName = v; }
    public String getWorkorderType() { return workorderType; }
    public void setWorkorderType(String v) { this.workorderType = v; }
    public String getOrderSource() { return orderSource; }
    public void setOrderSource(String v) { this.orderSource = v; }
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String v) { this.sourceCode = v; }
    public Long getSalesOrderLineId() { return salesOrderLineId; }
    public void setSalesOrderLineId(Long v) { this.salesOrderLineId = v; }
    public Long getProductId() { return productId; }
    public void setProductId(Long v) { this.productId = v; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String v) { this.productCode = v; }
    public String getProductName() { return productName; }
    public void setProductName(String v) { this.productName = v; }
    public String getProductSpc() { return productSpc; }
    public void setProductSpc(String v) { this.productSpc = v; }
    public Long getRouteProductId() { return routeProductId; }
    public void setRouteProductId(Long v) { this.routeProductId = v; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long v) { this.ownerId = v; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String v) { this.ownerName = v; }
    public Long getSelfUserId() { return selfUserId; }
    public void setSelfUserId(Long v) { this.selfUserId = v; }
    public String getSelfUsername() { return selfUsername; }
    public void setSelfUsername(String v) { this.selfUsername = v; }
    public String getRouteName() { return routeName; }
    public void setRouteName(String v) { this.routeName = v; }
    public String getUnitOfMeasure() { return unitOfMeasure; }
    public void setUnitOfMeasure(String v) { this.unitOfMeasure = v; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String v) { this.unitName = v; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal v) { this.quantity = v; }
    public BigDecimal getQuantityProduced() { return quantityProduced; }
    public void setQuantityProduced(BigDecimal v) { this.quantityProduced = v; }
    public BigDecimal getQuantityChanged() { return quantityChanged; }
    public void setQuantityChanged(BigDecimal v) { this.quantityChanged = v; }
    public BigDecimal getQuantityScheduled() { return quantityScheduled; }
    public void setQuantityScheduled(BigDecimal v) { this.quantityScheduled = v; }
    public Long getClientId() { return clientId; }
    public void setClientId(Long v) { this.clientId = v; }
    public String getClientCode() { return clientCode; }
    public void setClientCode(String v) { this.clientCode = v; }
    public String getClientName() { return clientName; }
    public void setClientName(String v) { this.clientName = v; }
    public String getClientOrderCode() { return clientOrderCode; }
    public void setClientOrderCode(String v) { this.clientOrderCode = v; }
    public String getProductSize() { return productSize; }
    public void setProductSize(String v) { this.productSize = v; }
    public String getPrintingReq() { return printingReq; }
    public void setPrintingReq(String v) { this.printingReq = v; }
    public String getCraftReq() { return craftReq; }
    public void setCraftReq(String v) { this.craftReq = v; }
    public String getRopeSpec() { return ropeSpec; }
    public void setRopeSpec(String v) { this.ropeSpec = v; }
    public String getPackageReq() { return packageReq; }
    public void setPackageReq(String v) { this.packageReq = v; }
    public String getShippingReq() { return shippingReq; }
    public void setShippingReq(String v) { this.shippingReq = v; }
    public Map<String, Object> getLineAttrs() { return lineAttrs; }
    public void setLineAttrs(Map<String, Object> v) { this.lineAttrs = v; }
    public String getOrderType() { return orderType; }
    public void setOrderType(String v) { this.orderType = v; }
    public Long getVendorId() { return vendorId; }
    public void setVendorId(Long v) { this.vendorId = v; }
    public String getVendorCode() { return vendorCode; }
    public void setVendorCode(String v) { this.vendorCode = v; }
    public String getVendorName() { return vendorName; }
    public void setVendorName(String v) { this.vendorName = v; }
    public Long getOutsourceFactoryId() { return outsourceFactoryId; }
    public void setOutsourceFactoryId(Long v) { this.outsourceFactoryId = v; }
    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String v) { this.batchCode = v; }
    public Date getRequestDate() { return requestDate; }
    public void setRequestDate(Date v) { this.requestDate = v; }
    public Date getCancelDate() { return cancelDate; }
    public void setCancelDate(Date v) { this.cancelDate = v; }
    public Date getFinishDate() { return finishDate; }
    public void setFinishDate(Date v) { this.finishDate = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }

    public String getTitle() { return title; }
    public void setTitle(String v) { this.title = v; }
    public Date getBillDate() { return billDate; }
    public void setBillDate(Date v) { this.billDate = v; }
    public Date getOrderDate() { return orderDate; }
    public void setOrderDate(Date v) { this.orderDate = v; }
    public String getProductionNo() { return productionNo; }
    public void setProductionNo(String v) { this.productionNo = v; }
    public BigDecimal getOrderQty() { return orderQty; }
    public void setOrderQty(BigDecimal v) { this.orderQty = v; }
    public String getBagMouth() { return bagMouth; }
    public void setBagMouth(String v) { this.bagMouth = v; }
    public String getBottomBoard() { return bottomBoard; }
    public void setBottomBoard(String v) { this.bottomBoard = v; }
    public String getMaterial() { return material; }
    public void setMaterial(String v) { this.material = v; }
    public BigDecimal getMaterialGram() { return materialGram; }
    public void setMaterialGram(BigDecimal v) { this.materialGram = v; }
    public String getRollWidth() { return rollWidth; }
    public void setRollWidth(String v) { this.rollWidth = v; }
    public BigDecimal getLossRate() { return lossRate; }
    public void setLossRate(BigDecimal v) { this.lossRate = v; }
    public BigDecimal getOrderWeight() { return orderWeight; }
    public void setOrderWeight(BigDecimal v) { this.orderWeight = v; }
    public BigDecimal getPlateCircumference() { return plateCircumference; }
    public void setPlateCircumference(BigDecimal v) { this.plateCircumference = v; }
    public String getProcessFlow() { return processFlow; }
    public void setProcessFlow(String v) { this.processFlow = v; }
    public String getProductImage() { return productImage; }
    public void setProductImage(String v) { this.productImage = v; }
    public String getSalesperson() { return salesperson; }
    public void setSalesperson(String v) { this.salesperson = v; }

    public Boolean getCreateSkuVariant() { return createSkuVariant; }
    public void setCreateSkuVariant(Boolean v) { this.createSkuVariant = v; }
    public String getBomChangeReason() { return bomChangeReason; }
    public void setBomChangeReason(String v) { this.bomChangeReason = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public String getSkuName() { return skuName; }
    public void setSkuName(String v) { this.skuName = v; }
    public List<String> getStatusList() { return statusList; }
    public void setStatusList(List<String> v) { this.statusList = v; }
    public BigDecimal getQuantityProducedMin() { return quantityProducedMin; }
    public void setQuantityProducedMin(BigDecimal v) { this.quantityProducedMin = v; }
    public BigDecimal getQuantityRecpt() { return quantityRecpt; }
    public void setQuantityRecpt(BigDecimal v) { this.quantityRecpt = v; }
    public Integer getOverdueDays() { return overdueDays; }
    public void setOverdueDays(Integer v) { this.overdueDays = v; }

    public Integer getCompletionRate() { return completionRate; }
    public void setCompletionRate(Integer v) { this.completionRate = v; }
    public String getCurrentStage() { return currentStage; }
    public void setCurrentStage(String v) { this.currentStage = v; }
    public String getCurrentProcessName() { return currentProcessName; }
    public void setCurrentProcessName(String v) { this.currentProcessName = v; }
    public Integer getPendingTaskCount() { return pendingTaskCount; }
    public void setPendingTaskCount(Integer v) { this.pendingTaskCount = v; }
    public Long getCurrentTaskId() { return currentTaskId; }
    public void setCurrentTaskId(Long v) { this.currentTaskId = v; }
    public String getActionKey() { return actionKey; }
    public void setActionKey(String v) { this.actionKey = v; }
    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String v) { this.actionLabel = v; }
    public String getActionPerm() { return actionPerm; }
    public void setActionPerm(String v) { this.actionPerm = v; }
    public Long getActionOutsourceOrderId() { return actionOutsourceOrderId; }
    public void setActionOutsourceOrderId(Long v) { this.actionOutsourceOrderId = v; }
    public Date getPlanEndTime() { return planEndTime; }
    public void setPlanEndTime(Date v) { this.planEndTime = v; }
    public Date getEstimatedEndTime() { return estimatedEndTime; }
    public void setEstimatedEndTime(Date v) { this.estimatedEndTime = v; }
    public Long getRemainingMinutes() { return remainingMinutes; }
    public void setRemainingMinutes(Long v) { this.remainingMinutes = v; }
    public Boolean getOnTime() { return onTime; }
    public void setOnTime(Boolean v) { this.onTime = v; }
    public List<com.ruoyi.system.domain.mes.pro.vo.ProTaskProgressStep> getSteps() { return steps; }
    public void setSteps(List<com.ruoyi.system.domain.mes.pro.vo.ProTaskProgressStep> v) { this.steps = v; }

    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
            .append("workorderId", getWorkorderId()).append("workorderCode", getWorkorderCode())
            .append("workorderName", getWorkorderName()).append("productId", getProductId())
            .append("quantity", getQuantity()).append("status", getStatus())
            .append("remark", getRemark()).append("createBy", getCreateBy())
            .append("createTime", getCreateTime()).append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime()).toString();
    }
}
