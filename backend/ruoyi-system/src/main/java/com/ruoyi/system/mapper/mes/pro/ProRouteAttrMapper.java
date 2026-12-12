package com.ruoyi.system.mapper.mes.pro;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.common.annotation.SkipFactoryId;
import com.ruoyi.system.domain.mes.pro.ProRouteAttr;

/**
 * 工艺路线生产属性绑定 Mapper
 *
 * @author qixiaoxia
 * @date 2026-12-12
 */
public interface ProRouteAttrMapper
{
    /** 查询路线已绑定的属性（配置页展示用） */
    List<ProRouteAttr> selectByRouteId(@Param("factoryId") Long factoryId, @Param("routeId") Long routeId);

    /** 查询路线生产属性 schema（仅 PRODUCTION 域，工单/流转单渲染用） */
    List<ProRouteAttr> selectProdAttrSchema(@Param("factoryId") Long factoryId, @Param("routeId") Long routeId);

    /** 全量覆盖前先删除路线绑定 */
    int deleteByRouteId(@Param("factoryId") Long factoryId, @Param("routeId") Long routeId);

    /** 批量新增绑定：批量 SQL 显式携带 factory_id，跳过拦截器注入避免列重复 */
    @SkipFactoryId
    int insertBatch(@Param("list") List<ProRouteAttr> list);
}
