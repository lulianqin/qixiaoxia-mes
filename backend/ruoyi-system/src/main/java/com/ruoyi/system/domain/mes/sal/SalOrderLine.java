package com.ruoyi.system.domain.mes.sal;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 销售订单明细行对象 qxx_sal_order_line
 * 用途:一单多产品,每行=一个产品(转工单到行级)。规格字段对齐工单便于1:1回填。
 * 已转量/可转量查询时按 sales_order_line_id 聚合 qxx_pro_workorder 计算,不存计数列。
 *
 * @author qixiaoxia
 * @date 2026-07-15
 */
public class SalOrderLine extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long lineId;
    private Long factoryId;
    private Long orderId;

    private Integer lineNo;

    /** 外部系统明细行ID/行号（ERP采购单明细） */
    private String externalLineId;

    private Long productId;
    private String productCode;

    /** 产品名称：外部单（ERP/SRM）保留源单据名称，手工/CRM 单为 MES 物料名称 */
    @Excel(name = "产品名称")
    private String productName;

    /** MES 产品名称：外部单映射到的 MES 物料名称，与源产品名称并列展示 */
    @Excel(name = "MES产品名称")
    private String mesProductName;

    /** 产品图片（ERP 采购单明细 ProductPhoto，完整 URL） */
    private String productPhoto;

    private String productSpc;
    private String unitOfMeasure;
    private String unitName;

    @Excel(name = "订单数量")
    private BigDecimal quantity;

    @Excel(name = "单价")
    private BigDecimal unitPrice;

    @Excel(name = "行金额")
    private BigDecimal lineAmount;

    private String spacing;
    private String productSize;

    /** 材质（ERP 采购单来源订单明细 Material） */
    private String material;

    /** 印刷（ERP 采购单来源订单明细 PrintingMode） */
    private String printingMode;

    /** 工艺（ERP 采购单来源订单明细 ProcessTxt） */
    private String processTxt;

    /** 合并展示值「材质；印刷」，保留旧字段兼容历史数据与产品建档 */
    private String printingReq;
    private String ropeSpec;
    private String packageReq;
    private String shippingReq;

    /** 开单时带出的产品-路线绑定ID(qxx_pro_route_product.record_id)，可人工改选 */
    private Long routeProductId;

    /** 路线编码冗余快照 */
    private String routeCode;

    /** 路线名称冗余快照 */
    private String routeName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date requestDate;

    /** 扩展属性(扁平JSON {attrCode:value}),分类驱动的动态属性快照,与订单业务字段平铺列并存 */
    private Map<String, Object> lineAttrs;

    /** 已转工单数量(查询时聚合 qxx_pro_workorder,非DB字段) */
    private transient BigDecimal quantityProduced;

    /** 可转数量 = 订单数量 - 已转工单数量(非DB字段) */
    private transient BigDecimal quantityConvertible;

    public Long getLineId() { return lineId; }
    public void setLineId(Long v) { this.lineId = v; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long v) { this.factoryId = v; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long v) { this.orderId = v; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer v) { this.lineNo = v; }
    public String getExternalLineId() { return externalLineId; }
    public void setExternalLineId(String v) { this.externalLineId = v; }
    public Long getProductId() { return productId; }
    public void setProductId(Long v) { this.productId = v; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String v) { this.productCode = v; }
    public String getProductName() { return productName; }
    public void setProductName(String v) { this.productName = v; }
    public String getProductPhoto() { return productPhoto; }
    public void setProductPhoto(String v) { this.productPhoto = v; }
    public String getMesProductName() { return mesProductName; }
    public void setMesProductName(String v) { this.mesProductName = v; }
    public String getProductSpc() { return productSpc; }
    public void setProductSpc(String v) { this.productSpc = v; }
    public String getUnitOfMeasure() { return unitOfMeasure; }
    public void setUnitOfMeasure(String v) { this.unitOfMeasure = v; }
    public String getUnitName() { return unitName; }
    public void setUnitName(String v) { this.unitName = v; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal v) { this.quantity = v; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }
    public BigDecimal getLineAmount() { return lineAmount; }
    public void setLineAmount(BigDecimal v) { this.lineAmount = v; }
    public String getSpacing() { return spacing; }
    public void setSpacing(String v) { this.spacing = v; }
    public String getProductSize() { return productSize; }
    public void setProductSize(String v) { this.productSize = v; }
    public String getMaterial() { return material; }
    public void setMaterial(String v) { this.material = v; }
    public String getPrintingMode() { return printingMode; }
    public void setPrintingMode(String v) { this.printingMode = v; }
    public String getProcessTxt() { return processTxt; }
    public void setProcessTxt(String v) { this.processTxt = v; }
    public String getPrintingReq() { return printingReq; }
    public void setPrintingReq(String v) { this.printingReq = v; }
    public String getRopeSpec() { return ropeSpec; }
    public void setRopeSpec(String v) { this.ropeSpec = v; }
    public String getPackageReq() { return packageReq; }
    public void setPackageReq(String v) { this.packageReq = v; }
    public String getShippingReq() { return shippingReq; }
    public void setShippingReq(String v) { this.shippingReq = v; }
    public Long getRouteProductId() { return routeProductId; }
    public void setRouteProductId(Long v) { this.routeProductId = v; }
    public String getRouteCode() { return routeCode; }
    public void setRouteCode(String v) { this.routeCode = v; }
    public String getRouteName() { return routeName; }
    public void setRouteName(String v) { this.routeName = v; }
    public Date getRequestDate() { return requestDate; }
    public void setRequestDate(Date v) { this.requestDate = v; }
    public Map<String, Object> getLineAttrs() { return lineAttrs; }
    public void setLineAttrs(Map<String, Object> v) { this.lineAttrs = v; }
    public BigDecimal getQuantityProduced() { return quantityProduced; }
    public void setQuantityProduced(BigDecimal v) { this.quantityProduced = v; }
    public BigDecimal getQuantityConvertible() { return quantityConvertible; }
    public void setQuantityConvertible(BigDecimal v) { this.quantityConvertible = v; }
}
