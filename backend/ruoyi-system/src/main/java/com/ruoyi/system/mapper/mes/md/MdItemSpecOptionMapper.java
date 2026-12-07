package com.ruoyi.system.mapper.mes.md;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.domain.mes.md.MdItemSpecOption;

/**
 * 物料规格选项字典 Mapper。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
public interface MdItemSpecOptionMapper
{
    /** 按分类+属性查询选项（配置页/选择器） */
    List<MdItemSpecOption> selectByTypeAndAttr(MdItemSpecOption query);

    /** 新增选项 */
    int insertMdItemSpecOption(MdItemSpecOption option);

    /** 修改选项 */
    int updateMdItemSpecOption(MdItemSpecOption option);

    /** 按分类+属性删除全部选项（批量保存前重建） */
    int deleteByTypeAndAttr(MdItemSpecOption query);

    /** 按ID删除（显式 factory_id 隔离） */
    int deleteByIds(@Param("factoryId") Long factoryId, @Param("optionIds") Long[] optionIds);

    /** 统计某属性被多少分类/选项引用（属性字典删除前校验可复用） */
    int countByAttrId(Long attrId);
}
