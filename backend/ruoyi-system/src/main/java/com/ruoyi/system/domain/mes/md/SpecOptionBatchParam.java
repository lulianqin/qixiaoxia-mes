package com.ruoyi.system.domain.mes.md;

import java.util.List;

/**
 * 规格选项批量保存参数。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
public class SpecOptionBatchParam
{
    private Long itemTypeId;
    private Long attrId;
    private List<MdItemSpecOption> options;

    public Long getItemTypeId() { return itemTypeId; }
    public void setItemTypeId(Long itemTypeId) { this.itemTypeId = itemTypeId; }

    public Long getAttrId() { return attrId; }
    public void setAttrId(Long attrId) { this.attrId = attrId; }

    public List<MdItemSpecOption> getOptions() { return options; }
    public void setOptions(List<MdItemSpecOption> options) { this.options = options; }
}
