package com.ruoyi.system.service.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProRouteAttr;

/**
 * 工艺路线生产属性绑定 Service
 *
 * @author qixiaoxia
 * @date 2026-12-12
 */
public interface IProRouteAttrService
{
    /** 查询路线已绑定属性（配置页） */
    List<ProRouteAttr> selectByRouteId(Long routeId);

    /**
     * 查询路线生产属性 schema；路线未配置时回退产品分类的生产属性。
     *
     * @param routeId   工艺路线ID
     * @param productId 产品ID（回退分类时使用）
     */
    List<ProRouteAttr> selectProdAttrSchema(Long routeId, Long productId);

    /** 全量保存路线属性绑定 */
    void saveBind(Long routeId, List<ProRouteAttr> binds);
}
