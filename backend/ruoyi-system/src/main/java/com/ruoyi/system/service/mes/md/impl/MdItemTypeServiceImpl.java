package com.ruoyi.system.service.mes.md.impl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.TreeSelect;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.mapper.mes.md.MdItemTypeMapper;
import com.ruoyi.system.service.mes.md.IMdItemTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 物料产品分类Service业务层处理（factory_id 由 FactoryIdInterceptor 自动注入）
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
@Service
public class MdItemTypeServiceImpl implements IMdItemTypeService
{
    @Autowired
    private MdItemTypeMapper mdItemTypeMapper;

    @Autowired
    private MdItemMapper mdItemMapper;

    @Override
    public List<MdItemType> selectMdItemTypeList(MdItemType mdItemType)
    {
        return mdItemTypeMapper.selectMdItemTypeList(mdItemType);
    }

    @Override
    public MdItemType selectMdItemTypeById(Long itemTypeId)
    {
        return mdItemTypeMapper.selectMdItemTypeById(itemTypeId);
    }

    /**
     * 沿父链合并默认单位：子类留空的字段继承最近一级祖先的值（与扩展属性继承同思路）。
     * 实例模式不参与继承，只取本类（chain 第一行 depth=0），避免改变既有建档口径。
     */
    @Override
    public MdItemType selectEffUnitDefaults(Long typeId)
    {
        MdItemType eff = new MdItemType();
        if (typeId == null || typeId <= 0)
        {
            return eff;
        }
        // 从分类自身取 factory_id 做 CTE 隔离，避免依赖 SecurityUtils（无登录上下文场景）
        MdItemType self = mdItemTypeMapper.selectMdItemTypeById(typeId);
        if (self == null || self.getFactoryId() == null)
        {
            return eff;
        }
        List<MdItemType> chain = mdItemTypeMapper.selectAncestorUnitDefaults(self.getFactoryId(), typeId);
        boolean first = true;
        for (MdItemType node : chain)
        {
            if (node == null)
            {
                continue;
            }
            if (first)
            {
                eff.setInstanceFlag(node.getInstanceFlag());
                first = false;
            }
            if (eff.getDefaultUnitOfMeasure() == null && StringUtils.isNotEmpty(node.getDefaultUnitOfMeasure()))
            {
                eff.setDefaultUnitOfMeasure(node.getDefaultUnitOfMeasure());
                eff.setDefaultUnitName(node.getDefaultUnitName());
            }
            if (eff.getDefaultUnit2() == null && StringUtils.isNotEmpty(node.getDefaultUnit2()))
            {
                eff.setDefaultUnit2(node.getDefaultUnit2());
                eff.setDefaultUnit2Name(node.getDefaultUnit2Name());
            }
            if (eff.getDefaultConversionRate() == null && node.getDefaultConversionRate() != null)
            {
                eff.setDefaultConversionRate(node.getDefaultConversionRate());
            }
        }
        return eff;
    }

    @Override
    public boolean checkItemTypeCodeUnique(MdItemType mdItemType)
    {
        MdItemType itemType = mdItemTypeMapper.checkItemTypeCodeUnique(mdItemType);
        Long itemTypeId = mdItemType.getItemTypeId() == null ? -1L : mdItemType.getItemTypeId();
        if (StringUtils.isNotNull(itemType) && itemType.getItemTypeId().longValue() != itemTypeId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    @Override
    public List<TreeSelect> buildItemTypeTreeSelect(List<MdItemType> itemTypes)
    {
        List<MdItemType> trees = buildTree(itemTypes);
        return trees.stream().map(this::convertToTreeSelect).collect(Collectors.toList());
    }

    private TreeSelect convertToTreeSelect(MdItemType itemType)
    {
        TreeSelect ts = new TreeSelect();
        ts.setId(itemType.getItemTypeId());
        ts.setLabel(itemType.getItemTypeName());
        ts.setDisabled("0".equals(itemType.getEnableFlag()));
        if (itemType.getChildren() != null && !itemType.getChildren().isEmpty())
        {
            ts.setChildren(itemType.getChildren().stream().map(this::convertToTreeSelect).collect(Collectors.toList()));
        }
        return ts;
    }

    /** 构建树形结构 */
    private List<MdItemType> buildTree(List<MdItemType> list)
    {
        List<MdItemType> returnList = new ArrayList<>();
        List<Long> idList = list.stream().map(MdItemType::getItemTypeId).collect(Collectors.toList());
        for (MdItemType node : list)
        {
            // 根节点：parentTypeId 为 null 或 0
            if (node.getParentTypeId() == null || node.getParentTypeId() == 0L)
            {
                recursionFn(list, node);
                returnList.add(node);
            }
        }
        if (returnList.isEmpty())
        {
            returnList = list;
        }
        return returnList;
    }

    /** 递归构建子节点 */
    private void recursionFn(List<MdItemType> list, MdItemType t)
    {
        List<MdItemType> children = getChildList(list, t);
        t.setChildren(children);
        for (MdItemType tChild : children)
        {
            recursionFn(list, tChild);
        }
    }

    private List<MdItemType> getChildList(List<MdItemType> list, MdItemType t)
    {
        List<MdItemType> childList = new ArrayList<>();
        for (MdItemType n : list)
        {
            if (n.getParentTypeId() != null && n.getParentTypeId().longValue() == t.getItemTypeId().longValue())
            {
                childList.add(n);
            }
        }
        return childList;
    }

    @Override
    public boolean canSetParentType(Long itemTypeId, Long parentTypeId)
    {
        if (itemTypeId == null || parentTypeId == null || parentTypeId == 0L)
        {
            return true; // 允许置为根节点
        }
        if (itemTypeId.equals(parentTypeId))
        {
            return false; // 不能选自己
        }
        List<Long> descendants = mdItemTypeMapper.selectDescendantIds(itemTypeId);
        return !descendants.contains(parentTypeId);
    }

    @Override
    public List<MdItemType> selectMdItemTypeListExcludeChild(Long itemTypeId)
    {
        List<MdItemType> allList = mdItemTypeMapper.selectMdItemTypeList(new MdItemType());
        // 获取当前节点及所有子孙节点ID
        List<Long> excludeIds = mdItemTypeMapper.selectDescendantIds(itemTypeId);
        // 移除排除的ID
        Iterator<MdItemType> it = allList.iterator();
        while (it.hasNext())
        {
            MdItemType t = it.next();
            if (excludeIds.contains(t.getItemTypeId()))
            {
                it.remove();
            }
        }
        return allList;
    }

    @Override
    public int insertMdItemType(MdItemType mdItemType)
    {
        mdItemType.setCreateTime(DateUtils.getNowDate());
        return mdItemTypeMapper.insertMdItemType(mdItemType);
    }    @Override
    public int updateMdItemType(MdItemType mdItemType)
    {
        mdItemType.setUpdateTime(DateUtils.getNowDate());
        return mdItemTypeMapper.updateMdItemType(mdItemType);
    }

    @Override
    public int deleteMdItemTypeById(Long itemTypeId)
    {
        return mdItemTypeMapper.deleteMdItemTypeById(itemTypeId);
    }

    @Override
    public int deleteMdItemTypeByIds(Long[] itemTypeIds)
    {
        for (Long itemTypeId : itemTypeIds)
        {
            checkChildExists(itemTypeId);
            checkItemReferenced(itemTypeId);
        }
        return mdItemTypeMapper.deleteMdItemTypeByIds(itemTypeIds);
    }

    /** 存在子分类时不允许删除，避免产生孤儿节点 */
    private void checkChildExists(Long itemTypeId)
    {
        // 必须按 parent_type_id 精确查询子分类（selectMdItemTypeList 不支持按父级过滤）
        if (!mdItemTypeMapper.selectMdItemTypeByParentId(itemTypeId).isEmpty())
        {
            MdItemType self = mdItemTypeMapper.selectMdItemTypeById(itemTypeId);
            String name = self == null ? String.valueOf(itemTypeId) : self.getItemTypeName();
            throw new ServiceException("分类【" + name + "】下存在子分类，不允许删除");
        }
    }

    /** 分类下存在未删除物料时不允许删除 */
    private void checkItemReferenced(Long itemTypeId)
    {
        MdItem query = new MdItem();
        query.setItemTypeId(itemTypeId);
        if (!mdItemMapper.selectMdItemList(query).isEmpty())
        {
            MdItemType self = mdItemTypeMapper.selectMdItemTypeById(itemTypeId);
            String name = self == null ? String.valueOf(itemTypeId) : self.getItemTypeName();
            throw new ServiceException("分类【" + name + "】下存在物料，不允许删除");
        }
    }
}
