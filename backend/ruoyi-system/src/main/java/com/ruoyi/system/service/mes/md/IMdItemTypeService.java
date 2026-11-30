package com.ruoyi.system.service.mes.md;

import java.util.List;
import com.ruoyi.common.core.domain.TreeSelect;
import com.ruoyi.system.domain.mes.md.MdItemType;

/**
 * 物料产品分类Service接口
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
public interface IMdItemTypeService
{
    public List<MdItemType> selectMdItemTypeList(MdItemType mdItemType);

    public MdItemType selectMdItemTypeById(Long itemTypeId);

    /**
     * 查分类有效默认单位（含父链继承）：每个字段取最近的非空祖先值。
     * factoryId 由本分类记录取得，不依赖登录上下文（定时任务/内部建档也可调用）。
     * 返回值里的 instanceFlag 只是本类的建档默认值（实例模式不参与继承，口径保持不变）。
     */
    public MdItemType selectEffUnitDefaults(Long typeId);

    public boolean checkItemTypeCodeUnique(MdItemType mdItemType);

    /** 构建树形选择（前端 treeselect 用） */
    public List<TreeSelect> buildItemTypeTreeSelect(List<MdItemType> itemTypes);

    /** 检查父类型是否合法（不能选自身或子孙节点） */
    public boolean canSetParentType(Long itemTypeId, Long parentTypeId);

    /** 排除自身及子孙节点（编辑时防止循环引用） */
    public List<MdItemType> selectMdItemTypeListExcludeChild(Long itemTypeId);

        public int insertMdItemType(MdItemType mdItemType);
    public int updateMdItemType(MdItemType mdItemType);

    public int deleteMdItemTypeById(Long itemTypeId);

    public int deleteMdItemTypeByIds(Long[] itemTypeIds);
}
