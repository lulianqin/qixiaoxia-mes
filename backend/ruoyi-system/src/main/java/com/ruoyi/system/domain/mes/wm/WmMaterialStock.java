package com.ruoyi.system.domain.mes.wm;

import java.math.BigDecimal;
import java.util.Date;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 库存记录表对象 qxx_wm_material_stock
 * 
 * @author qixiaoxia
 * @date 2026-06-12
 */
public class WmMaterialStock extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @Excel(name = "ID")
    private Long materialStockId;

    @Excel(name = "工厂ID")
    private Long factoryId;

    @Excel(name = "物料ID")
    private Long itemId;

    @Excel(name = "物料编码")
    private String itemCode;

    @Excel(name = "物料名称")
    private String itemName;

    @Excel(name = "规格型号")
    private String specification;

    @Excel(name = "主单位编码")
    private String unitOfMeasure;

    @Excel(name = "主单位名称")
    private String unitName;

    @Excel(name = "辅助单位编码")
    private String unit2;

    @Excel(name = "辅助单位名称")
    private String unit2Name;

    @Excel(name = "主单位→辅助单位换算率")
    private BigDecimal conversionRate;

    @Excel(name = "现有库存量")
    private BigDecimal quantityOnhand;

    @Excel(name = "现有库存量(辅)")
    private BigDecimal quantityOnhand2;

    @Excel(name = "可用库存量")
    private BigDecimal quantityAvailable;

    @Excel(name = "锁定库存量")
    private BigDecimal quantityLocked;

    @Excel(name = "可用库存量(辅)")
    private BigDecimal quantityAvailable2;

    @Excel(name = "批次ID")
    private Long batchId;

    @Excel(name = "批次编码")
    private String batchCode;

    @Excel(name = "仓库ID")
    private Long warehouseId;

    @Excel(name = "仓库编码")
    private String warehouseCode;

    @Excel(name = "仓库名称")
    private String warehouseName;

    @Excel(name = "库区ID")
    private Long locationId;

    @Excel(name = "库区编码")
    private String locationCode;

    @Excel(name = "库区名称")
    private String locationName;

    @Excel(name = "库位ID")
    private Long areaId;

    @Excel(name = "库位编码")
    private String areaCode;

    @Excel(name = "库位名称")
    private String areaName;

    @Excel(name = "供应商ID")
    private Long vendorId;

    @Excel(name = "供应商编码")
    private String vendorCode;

    @Excel(name = "供应商名称")
    private String vendorName;

    @Excel(name = "用途")
    private String usageDesc;

    @Excel(name = "客户ID")
    private Long clientId;

    @Excel(name = "客户名称")
    private String clientName;

    @Excel(name = "生产工单ID")
    private Long workorderId;

    @Excel(name = "生产工单编码")
    private String workorderCode;

    @Excel(name = "有效期至")
    private Date expireDate;

    @Excel(name = "生产批号")
    private String lotNumber;

    /** 客户PO号 */
    private String poNo;

    /** 来源系统订单号 */
    private String sourceOrderCode;

    @Excel(name = "质量状态:NORMAL-正常")
    private String qualityStatus;

    @Excel(name = "库存状态:NORMAL-正常")
    private String status;

    @Excel(name = "是否启用")
    private String enableFlag;

    @Excel(name = "盘点日期")
    private Date stocktakeDate;

    // ---- 以下为展示/查询字段，取自物料档案（非库存表字段）----
    /** 物料分类ID（查询参数） */
    private Long itemTypeId;

    /** 物料分类编码 */
    private String itemTypeCode;

    /** 物料分类名称 */
    @Excel(name = "物料分类")
    private String itemTypeName;

    /** 装箱规格（物料档案） */
    @Excel(name = "装箱规格")
    private String packageSpec;

    /** 物料分类扩展属性（门幅/克重/材质等，物料档案） */
    private java.util.Map<String, Object> itemExtAttrs;

    /**
     * 新增入参专用（非表字段）：逐实物实例明细（一卷/一根/一桶）。
     * 物料开启「逐实物管理」(instance_flag=1) 时必填，数量按各件合计写入库存桶。
     */
    private java.util.List<WmStockInstance> instances;

    public Long getMaterialStockId() { return materialStockId; }
    public void setMaterialStockId(Long v) { this.materialStockId = v; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long v) { this.factoryId = v; }

    public Long getItemId() { return itemId; }
    public void setItemId(Long v) { this.itemId = v; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String v) { this.itemCode = v; }

    public String getItemName() { return itemName; }
    public void setItemName(String v) { this.itemName = v; }

    public String getSpecification() { return specification; }
    public void setSpecification(String v) { this.specification = v; }

    public String getUnitOfMeasure() { return unitOfMeasure; }
    public void setUnitOfMeasure(String v) { this.unitOfMeasure = v; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String v) { this.unitName = v; }

    public String getUnit2() { return unit2; }
    public void setUnit2(String v) { this.unit2 = v; }

    public String getUnit2Name() { return unit2Name; }
    public void setUnit2Name(String v) { this.unit2Name = v; }

    public BigDecimal getConversionRate() { return conversionRate; }
    public void setConversionRate(BigDecimal v) { this.conversionRate = v; }

    public BigDecimal getQuantityOnhand() { return quantityOnhand; }
    public void setQuantityOnhand(BigDecimal v) { this.quantityOnhand = v; }

    public BigDecimal getQuantityOnhand2() { return quantityOnhand2; }
    public void setQuantityOnhand2(BigDecimal v) { this.quantityOnhand2 = v; }

    public BigDecimal getQuantityAvailable() { return quantityAvailable; }
    public void setQuantityAvailable(BigDecimal v) { this.quantityAvailable = v; }

    public BigDecimal getQuantityLocked() { return quantityLocked; }
    public void setQuantityLocked(BigDecimal v) { this.quantityLocked = v; }

    public BigDecimal getQuantityAvailable2() { return quantityAvailable2; }
    public void setQuantityAvailable2(BigDecimal v) { this.quantityAvailable2 = v; }

    public Long getBatchId() { return batchId; }
    public void setBatchId(Long v) { this.batchId = v; }

    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String v) { this.batchCode = v; }

    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long v) { this.warehouseId = v; }

    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String v) { this.warehouseCode = v; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String v) { this.warehouseName = v; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(Long v) { this.locationId = v; }

    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String v) { this.locationCode = v; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String v) { this.locationName = v; }

    public Long getAreaId() { return areaId; }
    public void setAreaId(Long v) { this.areaId = v; }

    public String getAreaCode() { return areaCode; }
    public void setAreaCode(String v) { this.areaCode = v; }

    public String getAreaName() { return areaName; }
    public void setAreaName(String v) { this.areaName = v; }

    public Long getVendorId() { return vendorId; }
    public void setVendorId(Long v) { this.vendorId = v; }

    public String getVendorCode() { return vendorCode; }
    public void setVendorCode(String v) { this.vendorCode = v; }

    public String getVendorName() { return vendorName; }
    public void setVendorName(String v) { this.vendorName = v; }

    public String getUsageDesc() { return usageDesc; }
    public void setUsageDesc(String v) { this.usageDesc = v; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long v) { this.clientId = v; }

    public String getClientName() { return clientName; }
    public void setClientName(String v) { this.clientName = v; }

    public Long getWorkorderId() { return workorderId; }
    public void setWorkorderId(Long v) { this.workorderId = v; }

    public String getWorkorderCode() { return workorderCode; }
    public void setWorkorderCode(String v) { this.workorderCode = v; }

    public Date getExpireDate() { return expireDate; }
    public void setExpireDate(Date v) { this.expireDate = v; }

    public String getLotNumber() { return lotNumber; }

    public String getPoNo() { return poNo; }

    public void setPoNo(String v) { this.poNo = v; }

    public String getSourceOrderCode() { return sourceOrderCode; }

    public void setSourceOrderCode(String v) { this.sourceOrderCode = v; }
    public void setLotNumber(String v) { this.lotNumber = v; }

    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String v) { this.qualityStatus = v; }

    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }

    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String v) { this.enableFlag = v; }

    public Date getStocktakeDate() { return stocktakeDate; }
    public void setStocktakeDate(Date v) { this.stocktakeDate = v; }

    public Long getItemTypeId() { return itemTypeId; }
    public void setItemTypeId(Long v) { this.itemTypeId = v; }

    public String getItemTypeCode() { return itemTypeCode; }
    public void setItemTypeCode(String v) { this.itemTypeCode = v; }

    public String getItemTypeName() { return itemTypeName; }
    public void setItemTypeName(String v) { this.itemTypeName = v; }

    public String getPackageSpec() { return packageSpec; }
    public void setPackageSpec(String v) { this.packageSpec = v; }

    public java.util.Map<String, Object> getItemExtAttrs() { return itemExtAttrs; }
    public void setItemExtAttrs(java.util.Map<String, Object> v) { this.itemExtAttrs = v; }

    public java.util.List<WmStockInstance> getInstances() { return instances; }
    public void setInstances(java.util.List<WmStockInstance> v) { this.instances = v; }

    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("materialStockId", getMaterialStockId())
            .append("itemCode", getItemCode())
            .append("itemName", getItemName())
            .append("unitName", getUnitName())
            .toString();
    }
}