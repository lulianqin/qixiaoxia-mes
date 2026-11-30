package com.ruoyi.system.domain.mes.md;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 物料产品对象 qxx_md_item
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
public class MdItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 产品物料ID */
    private Long itemId;

    /** 工厂ID */
    private Long factoryId;

    /** 产品物料编码 */
    @Excel(name = "物料编码")
    private String itemCode;

    /** 产品物料名称 */
    @Excel(name = "物料名称")
    private String itemName;

    /** 规格型号描述 */
    @Excel(name = "规格型号")
    private String specification;

    /** 物料主图 */
    private String imageUrl;

    /** 主单位编码 */
    @Excel(name = "主单位编码")
    private String unitOfMeasure;

    /** 主单位名称 */
    @Excel(name = "主单位名称")
    private String unitName;

    /** 辅助单位编码 */
    @Excel(name = "辅助单位编码")
    private String unit2;

    /** 辅助单位名称 */
    @Excel(name = "辅助单位名称")
    private String unit2Name;

    /** 主单位→辅助单位换算率 */
    @Excel(name = "换算率")
    private BigDecimal conversionRate;

    /** 物料类型ID */
    private Long itemTypeId;

    /** 物料类型编码 */
    private String itemTypeCode;

    /** 物料类型名称 */
    @Excel(name = "物料类型")
    private String itemTypeName;

    /** 父产品ID(0=SPU/原料,非0=变体) */
    private Long parentId;

    /** 产品类型筛选(spu=标准/variant=变体，仅查询参数用，非DB字段) */
    private String parentIdFilter;

    /** 物料类型ID列表(含子分类，仅查询参数用，非DB字段) */
    private List<Long> itemTypeIds;

    /** 仅查询未分类物料（item_type_id 为空或 0，仅查询参数用，非DB字段） */
    private Boolean uncategorized;

    /**
     * 实物实例模式（0-不建实例 / 1-强制逐件 / 2-自动单实例，仅库存新增建档时传参用，非DB字段）。
     * 携带时写入该物料的批次配置 instance_flag，不携带则沿用分类默认值。
     */
    private String instanceFlag;

    /** 产品尺寸 */
    @Excel(name = "产品尺寸")
    private String productSize;

    /** 装箱规格 */
    @Excel(name = "装箱规格")
    private String packageSpec;

    /** 印刷要求描述 */
    @Excel(name = "印刷要求")
    private String printingReq;

    /** 是否启用(1-是,0-否) */
    @Excel(name = "是否启用", readConverterExp = "1=是,0=否")
    private String enableFlag;

    /** 是否设置安全库存 */
    private String safeStockFlag;

    /** 安全库存最低量 */
    private BigDecimal minStock;

    /** 安全库存最高量 */
    private BigDecimal maxStock;

    /** 预警库存量 */
    private BigDecimal alertStock;

    /** 是否高价值物资 */
    private String highValue;

    /** 是否启用批次管理 */
    private String batchFlag;

    /** 默认采购价(元/主单位)，供应商未维护报价时兜底 */
    @Excel(name = "默认采购价")
    private BigDecimal defaultPurchasePrice;

    /** 默认税率(%) */
    @Excel(name = "默认税率")
    private BigDecimal defaultTaxRate;

    // ---- 扩展属性（分类驱动的动态属性，扁平 JSON {attrCode:value}） ----
    /** 扩展属性 JSON */
    private Map<String, Object> extAttrs;

    /** 规格指纹（SPU + 规格组合 SHA-256，用于同规格查重） */
    private String specFingerprint;

    /** 子规格（变体）数量，仅查询返回，非 DB 字段 */
    private Integer variantCount;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getUnitOfMeasure() { return unitOfMeasure; }
    public void setUnitOfMeasure(String unitOfMeasure) { this.unitOfMeasure = unitOfMeasure; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public String getUnit2() { return unit2; }
    public void setUnit2(String unit2) { this.unit2 = unit2; }

    public String getUnit2Name() { return unit2Name; }
    public void setUnit2Name(String unit2Name) { this.unit2Name = unit2Name; }

    public BigDecimal getConversionRate() { return conversionRate; }
    public void setConversionRate(BigDecimal conversionRate) { this.conversionRate = conversionRate; }

    public Long getItemTypeId() { return itemTypeId; }
    public void setItemTypeId(Long itemTypeId) { this.itemTypeId = itemTypeId; }

    public String getItemTypeCode() { return itemTypeCode; }
    public void setItemTypeCode(String itemTypeCode) { this.itemTypeCode = itemTypeCode; }

    public String getItemTypeName() { return itemTypeName; }
    public void setItemTypeName(String itemTypeName) { this.itemTypeName = itemTypeName; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getParentIdFilter() { return parentIdFilter; }
    public void setParentIdFilter(String parentIdFilter) { this.parentIdFilter = parentIdFilter; }

    public List<Long> getItemTypeIds() { return itemTypeIds; }
    public void setItemTypeIds(List<Long> itemTypeIds) { this.itemTypeIds = itemTypeIds; }
    public Boolean getUncategorized() { return uncategorized; }
    public void setUncategorized(Boolean uncategorized) { this.uncategorized = uncategorized; }

    public String getInstanceFlag() { return instanceFlag; }
    public void setInstanceFlag(String instanceFlag) { this.instanceFlag = instanceFlag; }

    public String getProductSize() { return productSize; }
    public void setProductSize(String productSize) { this.productSize = productSize; }

    public String getPackageSpec() { return packageSpec; }
    public void setPackageSpec(String packageSpec) { this.packageSpec = packageSpec; }

    public String getPrintingReq() { return printingReq; }
    public void setPrintingReq(String printingReq) { this.printingReq = printingReq; }

    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String enableFlag) { this.enableFlag = enableFlag; }

    public String getSafeStockFlag() { return safeStockFlag; }
    public void setSafeStockFlag(String safeStockFlag) { this.safeStockFlag = safeStockFlag; }

    public BigDecimal getMinStock() { return minStock; }
    public void setMinStock(BigDecimal minStock) { this.minStock = minStock; }

    public BigDecimal getMaxStock() { return maxStock; }
    public void setMaxStock(BigDecimal maxStock) { this.maxStock = maxStock; }

    public BigDecimal getAlertStock() { return alertStock; }
    public void setAlertStock(BigDecimal alertStock) { this.alertStock = alertStock; }

    public String getHighValue() { return highValue; }
    public void setHighValue(String highValue) { this.highValue = highValue; }

    public String getBatchFlag() { return batchFlag; }
    public void setBatchFlag(String batchFlag) { this.batchFlag = batchFlag; }

    public BigDecimal getDefaultPurchasePrice() { return defaultPurchasePrice; }
    public void setDefaultPurchasePrice(BigDecimal defaultPurchasePrice) { this.defaultPurchasePrice = defaultPurchasePrice; }

    public BigDecimal getDefaultTaxRate() { return defaultTaxRate; }
    public void setDefaultTaxRate(BigDecimal defaultTaxRate) { this.defaultTaxRate = defaultTaxRate; }

    public Map<String, Object> getExtAttrs() { return extAttrs; }
    public void setExtAttrs(Map<String, Object> extAttrs) { this.extAttrs = extAttrs; }

    public String getSpecFingerprint() { return specFingerprint; }
    public void setSpecFingerprint(String specFingerprint) { this.specFingerprint = specFingerprint; }

    public Integer getVariantCount() { return variantCount; }
    public void setVariantCount(Integer variantCount) { this.variantCount = variantCount; }

    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("itemId", getItemId())
            .append("itemCode", getItemCode())
            .append("itemName", getItemName())
            .append("specification", getSpecification())
            .append("unitOfMeasure", getUnitOfMeasure())
            .append("parentId", getParentId())
            .append("enableFlag", getEnableFlag())
            .toString();
    }
}
