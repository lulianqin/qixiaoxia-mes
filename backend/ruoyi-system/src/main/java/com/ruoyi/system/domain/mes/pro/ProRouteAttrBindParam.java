package com.ruoyi.system.domain.mes.pro;

import java.util.List;

/**
 * 工艺路线生产属性绑定请求体
 *
 * @author qixiaoxia
 * @date 2026-12-12
 */
public class ProRouteAttrBindParam
{
    /** 工艺路线ID */
    private Long routeId;

    /** 属性绑定列表（全量覆盖） */
    private List<ProRouteAttr> binds;

    public Long getRouteId() { return routeId; }
    public void setRouteId(Long routeId) { this.routeId = routeId; }
    public List<ProRouteAttr> getBinds() { return binds; }
    public void setBinds(List<ProRouteAttr> binds) { this.binds = binds; }
}
