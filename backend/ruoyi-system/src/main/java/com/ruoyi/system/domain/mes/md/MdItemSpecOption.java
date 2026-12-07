package com.ruoyi.system.domain.mes.md;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 物料规格选项字典对象 qxx_md_item_spec_option
 * <p>按「物料分类 + 属性」维护规格可选值；新增选项不会生成任何物料。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
public class MdItemSpecOption extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 选项ID */
    private Long optionId;

    /** 工厂ID */
    private Long factoryId;

    /** 物料分类ID */
    private Long itemTypeId;

    /** 属性ID */
    private Long attrId;

    /** 选项值 */
    private String optionValue;

    /** 排序号 */
    private Integer sortOrder;

    /** 是否启用(1-是,0-否) */
    private String enableFlag;

    public Long getOptionId() { return optionId; }
    public void setOptionId(Long optionId) { this.optionId = optionId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public Long getItemTypeId() { return itemTypeId; }
    public void setItemTypeId(Long itemTypeId) { this.itemTypeId = itemTypeId; }

    public Long getAttrId() { return attrId; }
    public void setAttrId(Long attrId) { this.attrId = attrId; }

    public String getOptionValue() { return optionValue; }
    public void setOptionValue(String optionValue) { this.optionValue = optionValue; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String enableFlag) { this.enableFlag = enableFlag; }
}
