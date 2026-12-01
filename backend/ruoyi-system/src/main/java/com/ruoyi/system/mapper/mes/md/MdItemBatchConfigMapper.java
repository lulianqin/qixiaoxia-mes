package com.ruoyi.system.mapper.mes.md;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.common.annotation.SkipFactoryId;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;

/**
 * 物料批次属性配置Mapper接口（factory_id 由 FactoryIdInterceptor 自动注入）
 */
public interface MdItemBatchConfigMapper
{
    public List<MdItemBatchConfig> selectMdItemBatchConfigList(MdItemBatchConfig config);
    public MdItemBatchConfig selectByItemId(Long itemId);
    public MdItemBatchConfig selectMdItemBatchConfigById(Long configId);
    public int insertMdItemBatchConfig(MdItemBatchConfig config);
    public int updateMdItemBatchConfig(MdItemBatchConfig config);
    public int deleteMdItemBatchConfigById(Long configId);
    public int deleteMdItemBatchConfigByIds(Long[] configIds);
    public int deleteByItemId(Long itemId);

    /**
     * 批量更新指定分类（含子分类）下已有物料的实例模式。
     * 复杂子查询 SQL 自行显式带 factory_id，跳过拦截器注入。
     */
    @SkipFactoryId
    int batchUpdateInstanceFlag(@Param("factoryId") Long factoryId,
                                @Param("typeIds") List<Long> typeIds,
                                @Param("instanceFlag") String instanceFlag,
                                @Param("updateBy") String updateBy);

    /**
     * 为指定分类（含子分类）下尚未建批次配置的物料补一行实例模式配置。
     */
    @SkipFactoryId
    int batchInsertInstanceConfig(@Param("factoryId") Long factoryId,
                                  @Param("typeIds") List<Long> typeIds,
                                  @Param("instanceFlag") String instanceFlag,
                                  @Param("createBy") String createBy);
}
