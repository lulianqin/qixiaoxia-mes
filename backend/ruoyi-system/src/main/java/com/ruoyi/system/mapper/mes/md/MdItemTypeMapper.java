package com.ruoyi.system.mapper.mes.md;

import java.util.List;
import com.ruoyi.common.annotation.SkipFactoryId;
import com.ruoyi.system.domain.mes.md.MdItemType;
import org.apache.ibatis.annotations.Param;

/**
 * 物料产品分类Mapper接口（factory_id 由 FactoryIdInterceptor 自动注入）
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
public interface MdItemTypeMapper
{
    public List<MdItemType> selectMdItemTypeList(MdItemType mdItemType);

    public MdItemType selectMdItemTypeById(Long itemTypeId);

    public MdItemType checkItemTypeCodeUnique(MdItemType mdItemType);

    /** 查询指定父ID下的子节点列表 */
    public List<MdItemType> selectMdItemTypeByParentId(Long parentTypeId);

    /** 递归查询指定节点及所有子孙节点（MySQL 8.0 递归CTE） */
    public List<Long> selectDescendantIds(Long itemTypeId);

    /**
     * 沿父链返回该分类及所有祖先的默认单位（按 depth 升序），由 Service 逐字段取最近非空值。
     * CTE 内部拦截器无法注入 factory_id，故 @SkipFactoryId，SQL 内显式隔离。
     */
    @SkipFactoryId
    public List<MdItemType> selectAncestorUnitDefaults(@Param("factoryId") Long factoryId,
                                                       @Param("typeId") Long typeId);

    public int insertMdItemType(MdItemType mdItemType);

    public int updateMdItemType(MdItemType mdItemType);

    public int deleteMdItemTypeById(Long itemTypeId);

    public int deleteMdItemTypeByIds(Long[] itemTypeIds);
}
