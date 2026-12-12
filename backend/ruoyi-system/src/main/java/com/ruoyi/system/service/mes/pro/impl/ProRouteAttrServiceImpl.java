package com.ruoyi.system.service.mes.pro.impl;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;
import com.ruoyi.system.domain.mes.pro.ProRouteAttr;
import com.ruoyi.system.mapper.mes.pro.ProRouteAttrMapper;
import com.ruoyi.system.service.mes.md.IMdItemService;
import com.ruoyi.system.service.mes.md.IMdItemTypeAttrService;
import com.ruoyi.system.service.mes.pro.IProRouteAttrService;

/**
 * 工艺路线生产属性绑定 Service 实现
 *
 * @author qixiaoxia
 * @date 2026-12-12
 */
@Service
public class ProRouteAttrServiceImpl implements IProRouteAttrService
{
    /** 生产属性域编码 */
    private static final String SCOPE_PRODUCTION = "PRODUCTION";

    @Autowired
    private ProRouteAttrMapper proRouteAttrMapper;

    @Autowired
    private IMdItemTypeAttrService mdItemTypeAttrService;

    @Autowired
    private IMdItemService mdItemService;

    @Override
    public List<ProRouteAttr> selectByRouteId(Long routeId)
    {
        if (routeId == null) return new ArrayList<>();
        return proRouteAttrMapper.selectByRouteId(SecurityUtils.getFactoryId(), routeId);
    }

    @Override
    public List<ProRouteAttr> selectProdAttrSchema(Long routeId, Long productId)
    {
        List<ProRouteAttr> list = routeId == null ? new ArrayList<>()
                : proRouteAttrMapper.selectProdAttrSchema(SecurityUtils.getFactoryId(), routeId);
        // 路线已配置则优先路线；未配置回退产品分类，避免存量工单生产属性空白
        if (list != null && !list.isEmpty()) return list;
        return fallbackFromProductCategory(productId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBind(Long routeId, List<ProRouteAttr> binds)
    {
        Long factoryId = SecurityUtils.getFactoryId();
        proRouteAttrMapper.deleteByRouteId(factoryId, routeId);
        List<ProRouteAttr> rows = new ArrayList<>();
        int sort = 0;
        if (binds != null)
        {
            for (ProRouteAttr bind : binds)
            {
                if (bind == null || bind.getAttrId() == null) continue;
                ProRouteAttr row = new ProRouteAttr();
                row.setFactoryId(factoryId);
                row.setRouteId(routeId);
                row.setAttrId(bind.getAttrId());
                row.setRequired("1".equals(bind.getRequired()) ? "1" : "0");
                row.setSortOrder(bind.getSortOrder() == null ? sort : bind.getSortOrder());
                row.setEnableFlag("1");
                row.setCreateBy(SecurityUtils.getUsername());
                row.setCreateTime(DateUtils.getNowDate());
                rows.add(row);
                sort++;
            }
        }
        if (!rows.isEmpty()) proRouteAttrMapper.insertBatch(rows);
    }

    /** 回退：按产品分类取生产属性（含父类继承），封装成路线属性结构 */
    private List<ProRouteAttr> fallbackFromProductCategory(Long productId)
    {
        List<ProRouteAttr> out = new ArrayList<>();
        if (productId == null) return out;
        MdItem item = mdItemService.selectMdItemById(productId);
        if (item == null || item.getItemTypeId() == null) return out;
        List<MdItemTypeAttr> defs = mdItemTypeAttrService.selectEffAttrSchema(
                SecurityUtils.getFactoryId(), item.getItemTypeId());
        if (defs == null) return out;
        for (MdItemTypeAttr def : defs)
        {
            if (!SCOPE_PRODUCTION.equals(def.getAttrScope())) continue;
            out.add(toRouteAttr(def));
        }
        return out;
    }

    private ProRouteAttr toRouteAttr(MdItemTypeAttr def)
    {
        ProRouteAttr attr = new ProRouteAttr();
        attr.setAttrId(def.getAttrId());
        attr.setRequired(def.getRequired());
        attr.setSortOrder(def.getSortOrder());
        attr.setEnableFlag("1");
        attr.setAttrCode(def.getAttrCode());
        attr.setAttrName(def.getAttrName());
        attr.setAttrType(def.getAttrType());
        attr.setAttrScope(def.getAttrScope());
        attr.setWidgetType(def.getWidgetType());
        attr.setAttrUnit(def.getAttrUnit());
        attr.setOptionsJson(def.getOptionsJson());
        attr.setInheritDepth(def.getInheritDepth() == null ? 0 : def.getInheritDepth() + 1);
        return attr;
    }
}
