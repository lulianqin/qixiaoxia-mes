package com.ruoyi.system.domain.mes.pro;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 工艺路线-生产属性绑定对象 qxx_pro_route_attr
 * <p>生产属性按工艺路线配置：同一产品分类下不同工艺（柔印/胶印）可有不同的生产属性表单。
 *
 * @author qixiaoxia
 * @date 2026-12-12
 */
public class ProRouteAttr extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    private Long id;

    /** 工厂ID */
    private Long factoryId;

    /** 工艺路线ID */
    private Long routeId;

    /** 属性ID */
    private Long attrId;

    /** 是否必填(1-是,0-否) */
    private String required;

    /** 路线内排序 */
    private Integer sortOrder;

    /** 是否启用(1-是,0-否) */
    private String enableFlag;

    // ---- 关联冗余字段（JOIN attr_def 带出，非本表列） ----

    /** 属性编码 */
    private String attrCode;

    /** 属性显示名 */
    private String attrName;

    /** 属性类型 */
    private String attrType;

    /** 属性域:PRODUCT-产品属性,PRODUCTION-生产/流转单属性,DOC-单据属性 */
    private String attrScope;

    /** 控件类型 */
    private String widgetType;

    /** 属性单位 */
    private String attrUnit;

    /** SELECT 选项 JSON */
    private String optionsJson;

    /** 继承深度（0=路线直接配置，>0=回退产品分类继承，前端展示 [继承] 用） */
    private Integer inheritDepth;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public Long getRouteId() { return routeId; }
    public void setRouteId(Long routeId) { this.routeId = routeId; }

    public Long getAttrId() { return attrId; }
    public void setAttrId(Long attrId) { this.attrId = attrId; }

    public String getRequired() { return required; }
    public void setRequired(String required) { this.required = required; }

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String enableFlag) { this.enableFlag = enableFlag; }

    public String getAttrCode() { return attrCode; }
    public void setAttrCode(String attrCode) { this.attrCode = attrCode; }

    public String getAttrName() { return attrName; }
    public void setAttrName(String attrName) { this.attrName = attrName; }

    public String getAttrType() { return attrType; }
    public void setAttrType(String attrType) { this.attrType = attrType; }

    public String getAttrScope() { return attrScope; }
    public void setAttrScope(String attrScope) { this.attrScope = attrScope; }

    public String getWidgetType() { return widgetType; }
    public void setWidgetType(String widgetType) { this.widgetType = widgetType; }

    public String getAttrUnit() { return attrUnit; }
    public void setAttrUnit(String attrUnit) { this.attrUnit = attrUnit; }

    public String getOptionsJson() { return optionsJson; }
    public void setOptionsJson(String optionsJson) { this.optionsJson = optionsJson; }

    public Integer getInheritDepth() { return inheritDepth; }
    public void setInheritDepth(Integer inheritDepth) { this.inheritDepth = inheritDepth; }
}
