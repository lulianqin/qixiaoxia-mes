package com.ruoyi.system.service.mes.pro.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.core.redis.RedisLockTemplate;
import com.ruoyi.common.enums.SalOrderType;
import com.ruoyi.common.enums.WmIssueConstants;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;
import com.ruoyi.system.mapper.mes.pro.ProWorkorderMapper;
import com.ruoyi.system.mapper.mes.sal.SalOrderMapper;
import com.ruoyi.system.mapper.mes.sal.SalOrderLineMapper;
import com.ruoyi.system.domain.mes.sal.SalOrder;
import com.ruoyi.system.domain.mes.sal.SalOrderLine;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.system.domain.mes.pro.ProConstants;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.ProWorkorderBom;
import com.ruoyi.system.domain.mes.pro.ProWorkorderDeviationVO;
import com.ruoyi.system.domain.mes.pro.ProOutsourceWorkorderInfoVO;
import com.ruoyi.system.domain.mes.pro.vo.ProTaskProgressRow;
import com.ruoyi.system.domain.mes.pro.vo.ProTaskProgressStep;
import com.ruoyi.system.service.mes.pro.IProFollowService;
import com.ruoyi.system.service.mes.pro.IProWorkorderBomService;
import com.ruoyi.system.service.mes.pro.IProWorkorderParamService;
import com.ruoyi.system.service.mes.pro.IProWorkorderService;
import com.ruoyi.system.service.mes.pro.ProProgressMath;
import com.ruoyi.system.domain.mes.pro.ProCard;
import com.ruoyi.system.domain.mes.wm.WmOutsourceOrder;
import com.ruoyi.system.domain.mes.wm.WmMaterialStock;
import com.ruoyi.system.domain.mes.wm.WmIssueHeader;
import com.ruoyi.system.domain.mes.wm.WmIssueLine;
import com.ruoyi.system.domain.mes.wm.WmWarehouse;
import com.ruoyi.system.service.mes.wm.IWmMaterialStockService;
import com.ruoyi.system.service.mes.wm.IWmIssueHeaderService;
import com.ruoyi.system.service.mes.wm.IWmIssueLineService;
import com.ruoyi.system.service.mes.wm.IWmWarehouseService;
import com.ruoyi.system.domain.mes.pro.ProWorkorderChange;
import com.ruoyi.system.service.mes.pro.IProWorkorderChangeService;
import com.ruoyi.system.service.mes.pro.IProQcBlockService;
import com.ruoyi.system.domain.mes.pro.ProWorkorderDetailVO;
import com.ruoyi.system.domain.mes.pro.ProWorkorderParam;
import com.ruoyi.system.domain.mes.pro.ProRouteProduct;
import com.ruoyi.system.domain.mes.pro.ProRoute;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdProductBom;
import com.ruoyi.system.service.mes.common.MesQuantityService;
import com.ruoyi.system.domain.mes.pro.ProRouteProcess;
import com.ruoyi.system.domain.mes.pro.ProParamTemplate;
import com.ruoyi.system.domain.mes.pro.ProProcess;
import com.ruoyi.system.domain.mes.pro.ProTask;
import com.ruoyi.system.service.mes.pro.IProRouteProductService;
import com.ruoyi.system.service.mes.pro.IProRouteService;
import com.ruoyi.system.service.mes.pro.IProRouteProcessService;
import com.ruoyi.system.service.mes.pro.IProParamTemplateService;
import com.ruoyi.system.service.mes.pro.IProProcessService;
import com.ruoyi.system.service.mes.pro.IProTaskService;
import com.ruoyi.system.service.mes.pro.IProRouteProductBomService;
import com.ruoyi.system.service.mes.pro.IProRouteProcessParamService;
import com.ruoyi.system.domain.mes.pro.ProRouteProductBom;
import com.ruoyi.system.domain.mes.pro.ProRouteProcessParam;
import com.ruoyi.system.event.mes.WorkorderStartedEvent;

/**
 * 生产工单Service业务层处理
 *
 * @author qixiaoxia
 * @date 2026-06-18
 */
@Service
public class ProWorkorderServiceImpl implements IProWorkorderService
{
    @Autowired
    private ProWorkorderMapper qxxProWorkorderMapper;

    @Autowired
    private SalOrderMapper salOrderMapper;

    @Autowired
    private SalOrderLineMapper salOrderLineMapper;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private IProWorkorderBomService proWorkorderBomService;

    @Autowired
    private IProWorkorderParamService proWorkorderParamService;

    @Autowired
    private IWmMaterialStockService wmMaterialStockService;

    @Autowired
    private com.ruoyi.system.service.mes.wm.IWmStockReservationService stockReservationService;

    @Autowired
    private IProWorkorderChangeService proWorkorderChangeService;

    @Autowired
    private IProQcBlockService qcBlockService;

    @Autowired
    private IProFollowService proFollowService;

    @Autowired
    private IProRouteProductService proRouteProductService;

    @Autowired
    private IProRouteService proRouteService;

    @Autowired
    private IProRouteProcessService proRouteProcessService;

    @Autowired
    private IProParamTemplateService proParamTemplateService;

    @Autowired
    private IProProcessService proProcessService;

    @Autowired
    private IProRouteProductBomService proRouteProductBomService;

    @Autowired
    private IProRouteProcessParamService proRouteProcessParamService;

    @Autowired
    private com.ruoyi.system.mapper.mes.wm.WmOutsourceOrderMapper wmOutsourceOrderMapper;

    @Autowired
    private com.ruoyi.system.mapper.mes.wm.WmOutsourceProcessLineMapper wmOutsourceProcessLineMapper;

    @Autowired
    private com.ruoyi.system.mapper.mes.wm.WmOutsourceProcessAttrMapper wmOutsourceProcessAttrMapper;

    @Autowired
    private com.ruoyi.system.mapper.mes.pur.PurOrderMapper purOrderMapper;

    @Autowired
    private com.ruoyi.system.service.mes.pur.IPurOrderLineService purOrderLineService;

    @Autowired
    private com.ruoyi.system.mapper.mes.wm.WmMaterialStockMapper wmMaterialStockMapper;

    @Autowired
    private com.ruoyi.system.service.mes.wm.OutsourceIssueHelper outsourceIssueHelper;

    @Autowired
    private com.ruoyi.system.service.mes.cal.IWorkCalendarService workCalendarService;

    @Autowired
    private IProTaskService proTaskService;

    @Autowired
    private IWmIssueHeaderService wmIssueHeaderService;

    @Autowired
    private IWmIssueLineService wmIssueLineService;

    @Autowired
    private IWmWarehouseService wmWarehouseService;

    @Autowired
    private com.ruoyi.system.service.mes.md.IMdItemService mdItemService;

    @Autowired
    private com.ruoyi.system.service.mes.md.IMdItemBatchConfigService mdItemBatchConfigService;

    @Autowired
    private com.ruoyi.system.service.mes.md.IMdProductBomService mdProductBomService;

    @Autowired
    private MesQuantityService mesQuantityService;

    @Autowired
    private RedisLockTemplate lockTemplate;

    @Autowired
    private PlatformTransactionManager txManager;

    @Autowired
    private com.ruoyi.system.mapper.mes.pro.ProCardMapper proCardMapper;
    @Autowired
    private com.ruoyi.system.mapper.mes.wm.WmIssueLineMapper wmIssueLineMapper;
    @Autowired
    private com.ruoyi.system.mapper.mes.pro.ProParamTemplateMapper proParamTemplateMapper;
    @Autowired
    private com.ruoyi.system.mapper.mes.pro.ProProcessMapper proProcessMapper;

    @Autowired
    private com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator autoCodeGenerator;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProWorkorderServiceImpl.class);

    /**
     * 查询生产工单
     *
     * @param workorderId 生产工单主键
     * @return 生产工单
     */
    @Override
    public ProWorkorder selectProWorkorderByWorkorderId(Long workorderId)
    {
        return qxxProWorkorderMapper.selectProWorkorderByWorkorderId(workorderId);
    }

    /**
     * 查询生产工单详情（含BOM、工序参数、路线工序、路线选项，一次返回前端所需全部数据）
     *
     * @param workorderId 生产工单主键
     * @return 生产工单详情VO
     */
    @Override
    public ProWorkorderDetailVO getWorkorderDetail(Long workorderId)
    {
        ProWorkorderDetailVO vo = new ProWorkorderDetailVO();
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        vo.setWorkorder(wo);

        // 预加载路线产品及路线工序（BOM和参数可能需要从路线模板回填，工序名用于富化）
        ProRouteProduct routeProduct = null;
        java.util.Set<Long> routePids = new java.util.HashSet<>();
        List<ProRouteProcess> cachedRouteProcesses = null;
        java.util.Map<Long, String> procNameMap = new java.util.HashMap<>();
        if (wo.getRouteProductId() != null)
        {
            routeProduct = proRouteProductService.selectProRouteProductByRecordId(wo.getRouteProductId());
            if (routeProduct != null)
            {
                ProRoute route = proRouteService.selectProRouteByRouteId(routeProduct.getRouteId());
                wo.setRouteName(route != null ? route.getRouteName() : null);
                cachedRouteProcesses = proRouteProcessService.selectProRouteProcessByRouteId(routeProduct.getRouteId());
                if (cachedRouteProcesses != null)
                    for (ProRouteProcess p : cachedRouteProcesses)
                    {
                        routePids.add(p.getProcessId());
                        procNameMap.put(p.getProcessId(), p.getProcessName());
                    }
            }
        }
        // 补全工序名：从工序主数据加载（路线工序可能不包含所有工序）
        List<ProProcess> allProcesses = proProcessService.selectProProcessList(new ProProcess());
        if (allProcesses != null)
            for (ProProcess p : allProcesses)
                procNameMap.putIfAbsent(p.getProcessId(), p.getProcessName());

        // 1. BOM 物料行 — 已保存数据优先，空则从工艺路线模板回填
        List<ProWorkorderBom> bomList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        if ((bomList == null || bomList.isEmpty()) && routeProduct != null)
        {
            List<ProRouteProductBom> routeBoms = proRouteProductBomService.selectProRouteProductBomByRouteId(routeProduct.getRouteId());
            if (routeBoms != null && !routeBoms.isEmpty())
            {
                bomList = new ArrayList<>();
                for (ProRouteProductBom rb : routeBoms)
                {
                    // 只加载匹配当前产品且属于路线工序的 BOM 行
                    if (rb.getProductId() != null && routeProduct.getItemId() != null
                            && !rb.getProductId().equals(routeProduct.getItemId()))
                        continue;
                    if (rb.getProcessId() != null && !routePids.isEmpty()
                            && !routePids.contains(rb.getProcessId()))
                        continue;
                    ProWorkorderBom bom = new ProWorkorderBom();
                    bom.setProcessId(rb.getProcessId());
                    bom.setProcessName(rb.getProcessId() != null ? procNameMap.getOrDefault(rb.getProcessId(), "") : "");
                    bom.setItemId(rb.getItemId());
                    bom.setItemCode(rb.getItemCode());
                    bom.setItemName(rb.getItemName());
                    bom.setItemSpc(rb.getSpecification());
                    bom.setUnitOfMeasure(rb.getUnitOfMeasure());
                    bom.setUnitName(rb.getUnitName());
                    bom.setItemOrProduct("RAW");
                    // 数量转换：Double → BigDecimal
                    if (rb.getQuantity() != null)
                        bom.setQuantity(new java.math.BigDecimal(rb.getQuantity()));
                    bomList.add(bom);
                }
            }
        }
        vo.setBomList(bomList != null ? bomList : new ArrayList<>());

        // 2. 工序参数 — 已保存数据优先，空则从工艺路线模板回填（L2→L1），并富化模板名称和工序名称
        List<ProWorkorderParam> rawParams = proWorkorderParamService.selectProWorkorderParamByWorkorderId(workorderId);
        if ((rawParams == null || rawParams.isEmpty()) && routeProduct != null)
        {
            // L2：路线工序参数
            List<ProRouteProcessParam> routeParams = proRouteProcessParamService.selectProRouteProcessParamByRouteProductId(wo.getRouteProductId());
            if (routeParams != null && !routeParams.isEmpty())
            {
                rawParams = new ArrayList<>();
                for (ProRouteProcessParam rpp : routeParams)
                {
                    ProWorkorderParam wp = new ProWorkorderParam();
                    wp.setRouteProductId(wo.getRouteProductId());
                    wp.setTemplateId(rpp.getTemplateId());
                    wp.setStandardValue(rpp.getParamValue());
                    rawParams.add(wp);
                }
            }
            else
            {
                // L1：参数模板（无 L2 数据时回退）
                List<ProParamTemplate> templates = proParamTemplateService.selectProParamTemplateList(new ProParamTemplate());
                if (templates != null && !templates.isEmpty())
                {
                    rawParams = new ArrayList<>();
                    for (ProParamTemplate t : templates)
                    {
                        if (!routePids.isEmpty() && t.getProcessId() != null
                                && !routePids.contains(t.getProcessId()))
                            continue;
                        ProWorkorderParam wp = new ProWorkorderParam();
                        wp.setRouteProductId(wo.getRouteProductId());
                        wp.setTemplateId(t.getTemplateId());
                        wp.setStandardValue(t.getDefaultValue());
                        rawParams.add(wp);
                    }
                }
            }
        }

        // 富化参数（模板名称 + 工序名称）
        if (rawParams != null && !rawParams.isEmpty())
        {
            List<ProParamTemplate> allTemplates = proParamTemplateService.selectProParamTemplateList(new ProParamTemplate());
            java.util.Map<Long, ProParamTemplate> tMap = new java.util.HashMap<>();
            if (allTemplates != null)
                for (ProParamTemplate t : allTemplates)
                    tMap.put(t.getTemplateId(), t);

            // 工序名已在预加载阶段准备好（procNameMap），直接复用

            List<java.util.Map<String, Object>> enrichedParams = new java.util.ArrayList<>();
            for (ProWorkorderParam p : rawParams)
            {
                java.util.Map<String, Object> ep = new java.util.HashMap<>();
                ep.put("recordId", p.getRecordId());
                ep.put("workorderId", p.getWorkorderId());
                ep.put("routeProductId", p.getRouteProductId());
                ep.put("templateId", p.getTemplateId());
                ep.put("factoryId", p.getFactoryId());

                ProParamTemplate tmpl = tMap.get(p.getTemplateId());
                String paramName = (tmpl != null) ? tmpl.getParamName() : "";
                String defVal = (tmpl != null) ? tmpl.getDefaultValue() : "";
                Long tmplProcessId = (tmpl != null) ? tmpl.getProcessId() : null;

                String stdVal = (p.getStandardValue() != null && !p.getStandardValue().isEmpty())
                        ? p.getStandardValue() : defVal;
                if ((stdVal == null || stdVal.isEmpty()) && p.getAdjustedValue() != null)
                    stdVal = p.getAdjustedValue();

                ep.put("standardValue", stdVal);
                ep.put("adjustedValue", p.getAdjustedValue());
                ep.put("remark", p.getRemark());

                String processName = procNameMap.get(tmplProcessId);
                ep.put("processId", tmplProcessId);
                ep.put("_processName", processName != null ? processName : "");
                ep.put("_paramName", paramName);
                ep.put("paramName", paramName);
                ep.put("imageUrl", tmpl != null ? tmpl.getImageUrl() : null);

                enrichedParams.add(ep);
            }
            vo.setParamList(enrichedParams);
        }
        else
        {
            vo.setParamList(new java.util.ArrayList<>());
        }

        // 3. 路线工序（用于 Step 2 accordion 骨架，复用预加载数据）
        vo.setRouteProcesses(cachedRouteProcesses != null ? cachedRouteProcesses : new java.util.ArrayList<>());

        // 4. 可选路线产品列表（编辑时用于路线下拉框切换）
        if (wo.getProductId() != null)
        {
            ProRouteProduct query = new ProRouteProduct();
            query.setItemId(wo.getProductId());
            List<ProRouteProduct> routeProducts = proRouteProductService.selectProRouteProductList(query);
            if (routeProducts != null && !routeProducts.isEmpty())
            {
                // 预加载所有路线名称
                List<ProRoute> allRoutes = proRouteService.selectProRouteList(new ProRoute());
                java.util.Map<Long, String> routeNameMap = new java.util.HashMap<>();
                if (allRoutes != null)
                {
                    for (ProRoute r : allRoutes)
                        routeNameMap.put(r.getRouteId(), 
    (r.getRouteName() != null && !r.getRouteName().isEmpty()) ? r.getRouteName() 
    : (r.getRouteCode() != null ? r.getRouteCode() : "路线#" + r.getRouteId()));
                }

                List<java.util.Map<String, Object>> routeOptions = new java.util.ArrayList<>();
                for (ProRouteProduct rp : routeProducts)
                {
                    java.util.Map<String, Object> opt = new java.util.HashMap<>();
                    opt.put("recordId", rp.getRecordId());
                    opt.put("routeId", rp.getRouteId());
                    opt.put("itemId", rp.getItemId());
                    opt.put("itemName", rp.getItemName());
                    opt.put("_routeName", routeNameMap.getOrDefault(rp.getRouteId(), "路线#" + rp.getRouteId()));
                    routeOptions.add(opt);
                }
                vo.setRouteOptions(routeOptions);
            }
            else
            {
                vo.setRouteOptions(new java.util.ArrayList<>());
            }
        }
        else
        {
            vo.setRouteOptions(new java.util.ArrayList<>());
        }

        return vo;
    }

    @Override
    public ProOutsourceWorkorderInfoVO getProcessInfoByWorkorderId(Long workorderId)
    {
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) throw new ServiceException("未找到工单：" + workorderId);

        ProOutsourceWorkorderInfoVO vo = new ProOutsourceWorkorderInfoVO();
        vo.setWorkorderId(wo.getWorkorderId());
        vo.setWorkorderCode(wo.getWorkorderCode());
        vo.setWorkorderName(wo.getWorkorderName());
        vo.setProductName(wo.getProductName());
        vo.setProductId(wo.getProductId());
        vo.setProductCode(wo.getProductCode());
        vo.setProductSpecification(wo.getProductSpc());
        vo.setProductUnitOfMeasure(wo.getUnitOfMeasure());
        vo.setProductUnitName(wo.getUnitName());
        vo.setProductQuantity(wo.getQuantity());

        Long routeId = resolveRouteId(wo);
        vo.setRouteId(routeId);
        vo.setActiveCardId(resolveActiveCardId(wo.getWorkorderId()));

        Map<Long, WmOutsourceOrder> existingByProcess = loadExistingOrderByProcess(wo.getWorkorderId());
        Map<Long, List<ProWorkorderBom>> bomByProcess = loadBomByProcess(wo.getWorkorderId());

        // 全部路线工序（含厂内/外协），按路线顺序返回
        List<ProRouteProcess> routeProcesses = routeId != null
                ? proRouteProcessService.selectProRouteProcessByRouteId(routeId) : new ArrayList<>();
        if (routeProcesses == null) routeProcesses = new ArrayList<>();
        routeProcesses.sort(Comparator.comparing(p -> p.getOrderNum() == null ? Integer.MAX_VALUE : p.getOrderNum()));

        List<ProOutsourceWorkorderInfoVO.OutsourceProcessItem> items = new ArrayList<>();
        for (ProRouteProcess rp : routeProcesses)
        {
            items.add(buildProcessItem(rp, existingByProcess, bomByProcess));
        }
        vo.setProcesses(items);
        return vo;
    }

    /** 已有加工单索引：单头工序 + 多工序行（取最先命中的单据，前端据此防重） */
    private Map<Long, WmOutsourceOrder> loadExistingOrderByProcess(Long workorderId)
    {
        Map<Long, WmOutsourceOrder> existingByProcess = new HashMap<>();
        List<WmOutsourceOrder> existingOrders = wmOutsourceOrderMapper.selectByWorkorderId(workorderId);
        if (existingOrders == null) return existingByProcess;
        for (WmOutsourceOrder o : existingOrders)
        {
            if (o.getProcessId() != null) existingByProcess.putIfAbsent(o.getProcessId(), o);
            List<com.ruoyi.system.domain.mes.wm.WmOutsourceProcessLine> lines =
                    wmOutsourceProcessLineMapper.selectByOrderId(o.getOrderId());
            if (lines == null) continue;
            for (com.ruoyi.system.domain.mes.wm.WmOutsourceProcessLine line : lines)
            {
                if (line.getProcessId() != null) existingByProcess.putIfAbsent(line.getProcessId(), o);
            }
        }
        return existingByProcess;
    }

    /** BOM 按工序分组（跳过未关联工序的产品级 BOM 行，与自动建草稿口径一致） */
    private Map<Long, List<ProWorkorderBom>> loadBomByProcess(Long workorderId)
    {
        List<ProWorkorderBom> bomList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        Map<Long, List<ProWorkorderBom>> bomByProcess = new LinkedHashMap<>();
        if (bomList == null) return bomByProcess;
        for (ProWorkorderBom bom : bomList)
        {
            if (bom.getProcessId() == null) continue;
            bomByProcess.computeIfAbsent(bom.getProcessId(), k -> new ArrayList<>()).add(bom);
        }
        return bomByProcess;
    }

    /** 组装单个工序节点：默认厂商、已有加工单、BOM 发料行、扩展属性模板 */
    private ProOutsourceWorkorderInfoVO.OutsourceProcessItem buildProcessItem(
            ProRouteProcess rp, Map<Long, WmOutsourceOrder> existingByProcess,
            Map<Long, List<ProWorkorderBom>> bomByProcess)
    {
        ProOutsourceWorkorderInfoVO.OutsourceProcessItem item = new ProOutsourceWorkorderInfoVO.OutsourceProcessItem();
        item.setProcessId(rp.getProcessId());
        item.setProcessCode(rp.getProcessCode());
        item.setProcessName(rp.getProcessName());
        item.setOrderNum(rp.getOrderNum());
        item.setIsOutsource(rp.getIsOutsource());
        item.setVendorId(rp.getVendorId());
        item.setVendorCode(rp.getVendorCode());
        item.setVendorName(rp.getVendorName());

        WmOutsourceOrder existing = existingByProcess.get(rp.getProcessId());
        if (existing != null)
        {
            item.setExistingOrderId(existing.getOrderId());
            item.setExistingOrderCode(existing.getOrderCode());
            item.setExistingStatus(existing.getStatus());
        }

        List<ProWorkorderBom> processBoms = bomByProcess.getOrDefault(rp.getProcessId(), new ArrayList<>());
        List<ProOutsourceWorkorderInfoVO.OutsourceBomLine> bomLines = new ArrayList<>();
        for (ProWorkorderBom bom : processBoms)
        {
            ProOutsourceWorkorderInfoVO.OutsourceBomLine line = new ProOutsourceWorkorderInfoVO.OutsourceBomLine();
            line.setItemId(bom.getItemId());
            line.setItemCode(bom.getItemCode());
            line.setItemName(bom.getItemName());
            line.setSpecification(bom.getItemSpc());
            line.setUnitOfMeasure(bom.getUnitOfMeasure());
            line.setUnitName(bom.getUnitName());
            line.setQuantity(bom.getTotalQuantity() != null ? bom.getTotalQuantity() : bom.getQuantity());
            bomLines.add(line);
        }
        item.setBomLines(bomLines);

        List<com.ruoyi.system.domain.mes.wm.WmOutsourceProcessAttr> attrSchema =
                wmOutsourceProcessAttrMapper.selectByProcessId(SecurityUtils.getFactoryId(), rp.getProcessId());
        item.setAttrSchema(attrSchema != null ? attrSchema : new ArrayList<>());
        return item;
    }

    /**
     * 查询工单外协发料信息（App"外协按工单发料"入口）。
     * 返回该工单所有外协工序(is_outsource=1)及其 BOM 发料行、默认厂商、已有外协单（防重复建单）。
     */
    @Override
    public ProOutsourceWorkorderInfoVO getOutsourceInfoByCode(String workorderCode)
    {
        ProWorkorder wo = qxxProWorkorderMapper.selectProWorkorderByWorkorderCode(workorderCode);
        if (wo == null) throw new ServiceException("未找到工单：" + workorderCode);

        ProOutsourceWorkorderInfoVO vo = new ProOutsourceWorkorderInfoVO();
        vo.setWorkorderId(wo.getWorkorderId());
        vo.setWorkorderCode(wo.getWorkorderCode());
        vo.setWorkorderName(wo.getWorkorderName());
        vo.setProductName(wo.getProductName());
        // 产品（含在制半成品）自身信息：外协发料可将产品本身作为发料行（如印刷后半成品直发加工厂）
        vo.setProductId(wo.getProductId());
        vo.setProductCode(wo.getProductCode());
        vo.setProductSpecification(wo.getProductSpc());
        vo.setProductUnitOfMeasure(wo.getUnitOfMeasure());
        vo.setProductUnitName(wo.getUnitName());
        vo.setProductQuantity(wo.getQuantity());

        // routeId：routeProductId → ProRouteProduct.routeId
        Long routeId = resolveRouteId(wo);
        vo.setRouteId(routeId);

        // 活跃流转卡（建单后用于标记 OUTSOURCING）
        vo.setActiveCardId(resolveActiveCardId(wo.getWorkorderId()));

        // 外协工序索引：processId → 路线工序(含默认厂商)
        Map<Long, ProRouteProcess> outsourceMap = outsourceIssueHelper.resolveOutsourceProcessMap(wo);

        // 一次查全该工单所有外协单，按 processId 分组取最新，消除 N+1
        Map<Long, WmOutsourceOrder> existingByProcess = new HashMap<>();
        List<WmOutsourceOrder> existingOrders = wmOutsourceOrderMapper.selectByWorkorderId(wo.getWorkorderId());
        if (existingOrders != null) {
            for (WmOutsourceOrder o : existingOrders) {
                if (o.getProcessId() == null) continue;
                // 已按 order_id desc 排序，首条即最新
                existingByProcess.putIfAbsent(o.getProcessId(), o);
            }
        }

        // BOM 按工序分组（与开工自动建草稿口径一致：跳过未关联工序的 BOM 行）
        List<ProWorkorderBom> bomList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(wo.getWorkorderId());
        Map<Long, List<ProWorkorderBom>> bomByProcess = new LinkedHashMap<>();
        if (bomList != null)
        {
            for (ProWorkorderBom bom : bomList)
            {
                if (bom.getProcessId() == null) continue;
                bomByProcess.computeIfAbsent(bom.getProcessId(), k -> new ArrayList<>()).add(bom);
            }
        }

        List<ProOutsourceWorkorderInfoVO.OutsourceProcessItem> items = new ArrayList<>();
        for (ProRouteProcess rp : outsourceMap.values().stream()
                .sorted(Comparator.comparing(p -> p.getOrderNum() == null ? Integer.MAX_VALUE : p.getOrderNum()))
                .collect(Collectors.toList()))
        {
            ProOutsourceWorkorderInfoVO.OutsourceProcessItem item = new ProOutsourceWorkorderInfoVO.OutsourceProcessItem();
            item.setProcessId(rp.getProcessId());
            item.setProcessCode(rp.getProcessCode());
            item.setProcessName(rp.getProcessName());
            item.setOrderNum(rp.getOrderNum());
            item.setVendorId(rp.getVendorId());
            item.setVendorCode(rp.getVendorCode());
            item.setVendorName(rp.getVendorName());

            // 已有外协单（任意状态）：前端据此防重，草稿可继续执行，其他状态只读展示
            WmOutsourceOrder existing = existingByProcess.get(rp.getProcessId());
            if (existing != null)
            {
                item.setExistingOrderId(existing.getOrderId());
                item.setExistingOrderCode(existing.getOrderCode());
                item.setExistingStatus(existing.getStatus());
            }

            // BOM 发料行（数量取预计总用量，空则回退单位用量）
            List<ProWorkorderBom> processBoms = bomByProcess.getOrDefault(rp.getProcessId(), new ArrayList<>());
            List<ProOutsourceWorkorderInfoVO.OutsourceBomLine> bomLines = new ArrayList<>();
            for (ProWorkorderBom bom : processBoms)
            {
                ProOutsourceWorkorderInfoVO.OutsourceBomLine line = new ProOutsourceWorkorderInfoVO.OutsourceBomLine();
                line.setItemId(bom.getItemId());
                line.setItemCode(bom.getItemCode());
                line.setItemName(bom.getItemName());
                line.setSpecification(bom.getItemSpc());
                line.setUnitOfMeasure(bom.getUnitOfMeasure());
                line.setUnitName(bom.getUnitName());
                line.setQuantity(bom.getTotalQuantity() != null ? bom.getTotalQuantity() : bom.getQuantity());
                bomLines.add(line);
            }
            item.setBomLines(bomLines);
            items.add(item);
        }
        vo.setOutsourceProcesses(items);
        return vo;
    }

    /** routeProductId → ProRouteProduct.routeId */
    private Long resolveRouteId(ProWorkorder wo)
    {
        if (wo == null || wo.getRouteProductId() == null) return null;
        ProRouteProduct rp = proRouteProductService.selectProRouteProductByRecordId(wo.getRouteProductId());
        return rp != null ? rp.getRouteId() : null;
    }

    /** 查工单一张活跃流转卡ID（无则 null） */
    private Long resolveActiveCardId(Long workorderId)
    {
        if (workorderId == null) return null;
        ProCard q = new ProCard();
        q.setWorkorderId(workorderId);
        q.setStatus("ACTIVE");
        List<ProCard> cards = proCardMapper.selectProCardList(q);
        return (cards != null && !cards.isEmpty()) ? cards.get(0).getCardId() : null;
    }

    /**
     * 查询生产工单列表
     *
     * @param proWorkorder 生产工单
     * @return 生产工单
     */
    @Override
    public List<ProWorkorder> selectProWorkorderList(ProWorkorder proWorkorder)
    {
        List<ProWorkorder> list = qxxProWorkorderMapper.selectProWorkorderList(proWorkorder);
        enrichRouteName(list);
        return list;
    }

    /** 列表回填工艺路线名称（作产品线展示），按路线ID缓存避免重复查询 */
    private void enrichRouteName(List<ProWorkorder> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        Map<Long, String> routeNameCache = new HashMap<>();
        Map<Long, Long> recordRouteCache = new HashMap<>();
        for (ProWorkorder wo : list)
        {
            if (wo.getRouteProductId() == null)
            {
                continue;
            }
            Long routeId = recordRouteCache.computeIfAbsent(wo.getRouteProductId(), rid -> {
                ProRouteProduct rp = proRouteProductService.selectProRouteProductByRecordId(rid);
                return rp == null ? null : rp.getRouteId();
            });
            if (routeId == null)
            {
                continue;
            }
            String routeName = routeNameCache.computeIfAbsent(routeId, id -> {
                ProRoute route = proRouteService.selectProRouteByRouteId(id);
                return route == null ? null : route.getRouteName();
            });
            wo.setRouteName(routeName);
        }
    }

    /**
     * 查询所有生产工单
     *
     * @return 生产工单集合
     */
    @Override
    public List<ProWorkorder> selectAll()
    {
        return qxxProWorkorderMapper.selectProWorkorderList(new ProWorkorder());
    }

    /**
     * 批量回填在制进度：完成率、当前工序、计划/预计完工、剩余工时、是否按期。
     * 一条 IN 聚合查询取回当前页所有工单的非终态任务，避免 N+1。
     */
    @Override
    public void enrichProgress(List<ProWorkorder> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        List<Long> ids = list.stream().map(ProWorkorder::getWorkorderId).collect(Collectors.toList());
        List<ProTaskProgressRow> rows = qxxProWorkorderMapper.selectActiveTasksByWorkorderIds(ids);
        Map<Long, List<ProTaskProgressRow>> byWo = rows.stream()
                .collect(Collectors.groupingBy(ProTaskProgressRow::getWorkorderId));
        Map<Long, List<ProTaskProgressStep>> stepMap = qxxProWorkorderMapper
                .selectProcessStepsByWorkorderIds(ids).stream()
                .collect(Collectors.groupingBy(ProTaskProgressStep::getWorkorderId));
        Long factoryId = SecurityUtils.getFactoryId();
        Date now = new Date();
        for (ProWorkorder wo : list)
        {
            List<ProTaskProgressStep> steps = stepMap.getOrDefault(wo.getWorkorderId(), List.of());
            wo.setSteps(steps);
            fillOneProgress(wo, byWo.getOrDefault(wo.getWorkorderId(), List.of()),
                    !steps.isEmpty(), now, factoryId);
        }
    }

    @Override
    public int countMobileWorkorders(String status)
    {
        return qxxProWorkorderMapper.countMobileWorkorders(status);
    }

    @Override
    public int countMobilePendingTasks(String status)
    {
        return qxxProWorkorderMapper.countMobilePendingTasks(status);
    }

    private void fillOneProgress(ProWorkorder wo, List<ProTaskProgressRow> tasks,
            boolean hasScheduledTasks, Date now, Long factoryId)
    {
        wo.setCompletionRate(ProProgressMath.percent(wo.getQuantityProduced(), wo.getQuantity()));
        String status = wo.getStatus();
        String stage = ProProgressMath.resolveStage(status, tasks, hasScheduledTasks);
        if (stage == null)
        {
            wo.setRemainingMinutes(0L);
            return;
        }
        wo.setCurrentStage(stage);
        if (ProProgressMath.STAGE_PENDING_COMPLETE.equals(stage)
                || ProProgressMath.STAGE_UNSCHEDULED.equals(stage))
        {
            wo.setRemainingMinutes(ProProgressMath.STAGE_PENDING_COMPLETE.equals(stage) ? 0L : null);
            return;
        }
        wo.setCurrentProcessName(ProProgressMath.currentProcessName(tasks));
        wo.setPlanEndTime(latestEndTime(tasks));
        long remainingSecs = ProProgressMath.remainingSeconds(status, tasks);
        wo.setRemainingMinutes(remainingSecs / 60);
        if (remainingSecs > 0)
        {
            Date eta = workCalendarService.calculateEndTime(now, remainingSecs, factoryId);
            wo.setEstimatedEndTime(eta);
            if (wo.getPlanEndTime() != null)
            {
                wo.setOnTime(!eta.after(wo.getPlanEndTime()));
            }
        }
    }

    private Date latestEndTime(List<ProTaskProgressRow> tasks)
    {
        return tasks.stream()
                .map(ProTaskProgressRow::getEndTime)
                .filter(Objects::nonNull)
                .max(Date::compareTo)
                .orElse(null);
    }

    @Override
    public ProWorkorder selectProWorkorderByWorkorderCode(String workorderCode)
    {
        return qxxProWorkorderMapper.selectProWorkorderByWorkorderCode(workorderCode);
    }

    /**
     * 检查工单编码唯一性
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    @Override
    public boolean checkWorkorderCodeUnique(ProWorkorder proWorkorder)
    {
        ProWorkorder existing = qxxProWorkorderMapper.checkWorkorderCodeUnique(proWorkorder.getWorkorderCode());
        if (existing == null) return true;
        if (existing.getWorkorderId().equals(proWorkorder.getWorkorderId())) return true;
        throw new ServiceException("工单编码[" + proWorkorder.getWorkorderCode() + "]已存在");
    }

    /**
     * 新增生产工单
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    @Override
    @Transactional
    public int insertProWorkorder(ProWorkorder proWorkorder)
    {
        proWorkorder.setCreateTime(DateUtils.getNowDate());
        proWorkorder.setCreateBy(SecurityUtils.getUsername());
        if (proWorkorder.getStatus() == null) proWorkorder.setStatus("PREPARE");
        if (proWorkorder.getWorkorderType() == null) proWorkorder.setWorkorderType("SELF");
        if (proWorkorder.getOrderType() == null) proWorkorder.setOrderType(SalOrderType.STANDARD.getCode());
        if (proWorkorder.getOrderSource() == null) proWorkorder.setOrderSource("MANUAL");
        applyRouteOwnerDefault(proWorkorder);
        fillOwnerSnapshot(proWorkorder);
        return qxxProWorkorderMapper.insertProWorkorder(proWorkorder);
    }

    /**
     * 修改生产工单
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    @Override
    @Transactional
    public ProWorkorder generateFlowSheet(Long workorderId, ProWorkorder patch)
    {
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) throw new ServiceException("工单不存在");

        ProWorkorder data = new ProWorkorder();
        data.setWorkorderId(workorderId);
        data.setTitle(StringUtils.isEmpty(wo.getTitle()) ? "生产流转单" : wo.getTitle());
        if (wo.getBillDate() == null) data.setBillDate(DateUtils.getNowDate());

        // 下单日期/订单数量/业务员以销售订单为准
        fillFlowSheetOrderInfo(wo, findSourceOrder(wo), data);
        if (StringUtils.isEmpty(wo.getProductionNo()))
        {
            String base = StringUtils.isNotEmpty(wo.getSourceCode()) ? wo.getSourceCode() : wo.getWorkorderCode();
            Integer max = qxxProWorkorderMapper.selectMaxProductionSeq(base);
            int seq = (max == null ? 0 : max) + 1;
            data.setProductionNo(base + "-s" + seq);
        }

        // 人工补全字段覆盖自动值
        if (patch != null)
        {
            if (patch.getTitle() != null) data.setTitle(patch.getTitle());
            if (patch.getBillDate() != null) data.setBillDate(patch.getBillDate());
            if (patch.getOrderDate() != null) data.setOrderDate(patch.getOrderDate());
            if (patch.getOrderQty() != null) data.setOrderQty(patch.getOrderQty());
            if (patch.getBagMouth() != null) data.setBagMouth(patch.getBagMouth());
            if (patch.getBottomBoard() != null) data.setBottomBoard(patch.getBottomBoard());
            if (patch.getMaterial() != null) data.setMaterial(patch.getMaterial());
            if (patch.getMaterialGram() != null) data.setMaterialGram(patch.getMaterialGram());
            if (patch.getRollWidth() != null) data.setRollWidth(patch.getRollWidth());
            if (patch.getLossRate() != null) data.setLossRate(patch.getLossRate());
            if (patch.getOrderWeight() != null) data.setOrderWeight(patch.getOrderWeight());
            if (patch.getPlateCircumference() != null) data.setPlateCircumference(patch.getPlateCircumference());
            if (patch.getProcessFlow() != null) data.setProcessFlow(patch.getProcessFlow());
            if (patch.getProductImage() != null) data.setProductImage(patch.getProductImage());
            if (patch.getSalesperson() != null) data.setSalesperson(patch.getSalesperson());
            // 流转单可编辑的文本要求字段
            if (patch.getPrintingReq() != null) data.setPrintingReq(patch.getPrintingReq());
            if (patch.getCraftReq() != null) data.setCraftReq(patch.getCraftReq());
            if (patch.getPackageReq() != null) data.setPackageReq(patch.getPackageReq());
            if (patch.getShippingReq() != null) data.setShippingReq(patch.getShippingReq());
            if (patch.getRemark() != null) data.setRemark(patch.getRemark());
            // 产品属性/生产属性：与工单已有扩展属性合并，只覆盖本次提交的键
            if (patch.getLineAttrs() != null && !patch.getLineAttrs().isEmpty())
            {
                Map<String, Object> merged = new LinkedHashMap<>();
                if (wo.getLineAttrs() != null) merged.putAll(wo.getLineAttrs());
                merged.putAll(patch.getLineAttrs());
                data.setLineAttrs(merged);
            }
        }

        data.setUpdateBy(SecurityUtils.getUsername());
        data.setUpdateTime(DateUtils.getNowDate());
        qxxProWorkorderMapper.updateProWorkorder(data);
        return selectProWorkorderByWorkorderId(workorderId);
    }

    @Override
    public ProWorkorder enrichFlowSheet(ProWorkorder workorder)
    {
        if (workorder == null) return null;
        fillFlowSheetOrderInfo(workorder, findSourceOrder(workorder), workorder);
        return workorder;
    }

    private SalOrder findSourceOrder(ProWorkorder wo)
    {
        if (StringUtils.isEmpty(wo.getSourceCode())) return null;
        return salOrderMapper.selectSalOrderByOrderCode(wo.getSourceCode());
    }

    /** 流转单下单日期/订单数量/业务员：优先销售订单，订单数量取对应销售明细行数量 */
    private void fillFlowSheetOrderInfo(ProWorkorder wo, SalOrder order, ProWorkorder target)
    {
        if (order == null) return;
        Date orderDate = order.getOrderDate() != null ? order.getOrderDate() : order.getCreateTime();
        if (orderDate != null) target.setOrderDate(orderDate);
        BigDecimal qty = resolveOrderQuantity(wo, order);
        if (qty != null) target.setOrderQty(qty);
        if (StringUtils.isNotEmpty(order.getSalesperson())) target.setSalesperson(order.getSalesperson());
    }

    private BigDecimal resolveOrderQuantity(ProWorkorder wo, SalOrder order)
    {
        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(order.getOrderId());
        if (lines == null || lines.isEmpty()) return null;
        if (wo.getSalesOrderLineId() != null)
        {
            for (SalOrderLine line : lines)
            {
                if (wo.getSalesOrderLineId().equals(line.getLineId())) return line.getQuantity();
            }
        }
        if (wo.getProductId() != null)
        {
            for (SalOrderLine line : lines)
            {
                if (wo.getProductId().equals(line.getProductId())) return line.getQuantity();
            }
        }
        return lines.size() == 1 ? lines.get(0).getQuantity() : null;
    }

    @Override
    @Transactional
    public int updateProWorkorder(ProWorkorder proWorkorder)
    {
        // 获取修改前的工单，用于变更对比
        ProWorkorder old = selectProWorkorderByWorkorderId(proWorkorder.getWorkorderId());
        proWorkorder.setUpdateTime(DateUtils.getNowDate());
        proWorkorder.setUpdateBy(SecurityUtils.getUsername());
        fillOwnerSnapshot(proWorkorder);
        int rows = qxxProWorkorderMapper.updateProWorkorder(proWorkorder);
        // 动态 update 无法把负责人置空，前端清空负责人时单独精准更新
        if (proWorkorder.getOwnerId() == null)
        {
            qxxProWorkorderMapper.clearProWorkorderOwner(proWorkorder.getWorkorderId());
        }

        // 非 PREPARE 状态的工单修改需记录变更（PREPARE 状态可自由修改）
        if (old != null && !"PREPARE".equals(old.getStatus()))
        {
            recordChange(old, proWorkorder, "BOM/QTY/PARAM/STATUS", "工单修改");
        }

        return rows;
    }

    /** 回填工单负责人快照：负责人ID转昵称（无昵称回退登录名） */
    private void fillOwnerSnapshot(ProWorkorder proWorkorder)
    {
        if (proWorkorder.getOwnerId() == null)
        {
            proWorkorder.setOwnerName(null);
            return;
        }
        SysUser user = userService.selectUserById(proWorkorder.getOwnerId());
        if (user == null)
        {
            throw new ServiceException("指定的工单负责人不存在：" + proWorkorder.getOwnerId());
        }
        proWorkorder.setOwnerName(user.getNickName() != null ? user.getNickName() : user.getUserName());
    }

    /** 工单未指定负责人时，继承工艺路线（产品线）负责人 */
    private void applyRouteOwnerDefault(ProWorkorder proWorkorder)
    {
        if (proWorkorder.getOwnerId() != null || proWorkorder.getRouteProductId() == null)
        {
            return;
        }
        ProRouteProduct routeProduct = proRouteProductService.selectProRouteProductByRecordId(proWorkorder.getRouteProductId());
        if (routeProduct == null || routeProduct.getRouteId() == null)
        {
            return;
        }
        ProRoute route = proRouteService.selectProRouteByRouteId(routeProduct.getRouteId());
        if (route != null && route.getOwnerId() != null)
        {
            proWorkorder.setOwnerId(route.getOwnerId());
        }
    }

    /** 记录工单变更 */
    private void recordChange(ProWorkorder old, ProWorkorder newWo, String changeType, String reason)
    {
        try {
            // 对比关键字段
            if (!nullSafeEquals(old.getQuantity(), newWo.getQuantity()))
                createChange(newWo.getWorkorderId(), "QTY", "quantity", String.valueOf(old.getQuantity()), String.valueOf(newWo.getQuantity()), reason);
            if (!nullSafeEquals(old.getStatus(), newWo.getStatus()))
                createChange(newWo.getWorkorderId(), "STATUS", "status", old.getStatus(), newWo.getStatus(), reason);
            if (!nullSafeEquals(old.getProductId(), newWo.getProductId()))
                createChange(newWo.getWorkorderId(), "PRODUCT", "productId", String.valueOf(old.getProductId()), String.valueOf(newWo.getProductId()), reason);
            if (!nullSafeEquals(old.getRequestDate(), newWo.getRequestDate()))
                createChange(newWo.getWorkorderId(), "DATE", "requestDate", old.getRequestDate() != null ? old.getRequestDate().toString() : null, newWo.getRequestDate() != null ? newWo.getRequestDate().toString() : null, reason);
        } catch (Exception ignored) { /* 变更记录不影响主流程 */ }
    }

    private boolean nullSafeEquals(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    private void createChange(Long workorderId, String changeType, String fieldName, String oldValue, String newValue, String reason)
    {
        ProWorkorderChange change = new ProWorkorderChange();
        change.setWorkorderId(workorderId);
        change.setChangeType(changeType);
        change.setFieldName(fieldName);
        change.setOldValue(oldValue);
        change.setNewValue(newValue);
        change.setChangeReason(reason);
        change.setStatus("APPROVED"); // 直接生效（后续可改为 PENDING 审批流）
        change.setCreateBy(SecurityUtils.getUsername());
        change.setCreateTime(DateUtils.getNowDate());
        proWorkorderChangeService.insertProWorkorderChange(change);
    }

    /** BOM 调整前快照：processId:itemId -> 单位用量 */
    private Map<String, BigDecimal> snapshotBomQty(Long workorderId)
    {
        Map<String, BigDecimal> map = new HashMap<>();
        List<ProWorkorderBom> list = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        if (list == null) return map;
        for (ProWorkorderBom bom : list)
        {
            map.put(bomKey(bom), bom.getQuantity());
        }
        return map;
    }

    /** 对比保存后的 BOM，数量变化逐行写入工单变更记录 */
    private void recordBomChanges(Long workorderId, Map<String, BigDecimal> oldMap, String reason)
    {
        List<ProWorkorderBom> newList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        if (newList == null) return;
        String changeReason = (reason == null || reason.trim().isEmpty()) ? "工单编辑调整BOM" : reason.trim();
        for (ProWorkorderBom bom : newList)
        {
            BigDecimal oldQty = oldMap.get(bomKey(bom));
            BigDecimal newQty = bom.getQuantity();
            if (oldQty == null || newQty == null || oldQty.compareTo(newQty) == 0) continue;
            createChange(workorderId, "BOM", bom.getItemCode(),
                    oldQty.stripTrailingZeros().toPlainString(),
                    newQty.stripTrailingZeros().toPlainString(), changeReason);
        }
    }

    private String bomKey(ProWorkorderBom bom)
    {
        return (bom.getProcessId() == null ? "0" : bom.getProcessId()) + ":" + bom.getItemId();
    }

    /**
     * 批量删除生产工单
     *
     * @param workorderIds 需要删除的生产工单主键
     * @return 结果
     */
    @Override
    public int deleteProWorkorderByWorkorderIds(Long[] workorderIds)
    {
        if (workorderIds != null) {
            for (Long workorderId : workorderIds) stockReservationService.releaseByWorkorder(workorderId);
        }
        return qxxProWorkorderMapper.deleteProWorkorderByWorkorderIds(workorderIds);
    }

    /**
     * 删除生产工单信息
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    @Override
    public int deleteProWorkorderByWorkorderId(Long workorderId)
    {
        stockReservationService.releaseByWorkorder(workorderId);
        return qxxProWorkorderMapper.deleteProWorkorderByWorkorderId(workorderId);
    }

    /**
     * 开工：PREPARE → PRODUCING
     * 状态校验 + 更新状态 + 记录开工时间
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    @Override
    @Transactional
    public int startProduction(Long workorderId)
    {
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) {
            throw new ServiceException("工单不存在");
        }
        if (!"PREPARE".equals(wo.getStatus())) {
            throw new ServiceException("只有待生产状态的工单才能开工，当前状态：" + wo.getStatus());
        }
        // 质检闸门：任一待下发任务上游检验不合格且未放行时阻止工单开工
        qcBlockService.assertWorkorderStartable(workorderId);
        wo.setStatus("PRODUCING");
        wo.setUpdateTime(DateUtils.getNowDate());
        wo.setUpdateBy(SecurityUtils.getUsername());
        int rows = qxxProWorkorderMapper.updateProWorkorder(wo);
        // 级联：工单开工 → 该工单下所有 NORMAL/PREPARE 任务批量下发为 DISPATCHED（已下发待开工）
        proTaskService.dispatchByWorkorder(workorderId);
        // 开工自动建流转卡（一工单至少一张卡，追溯载体）
        try {
            ensureDefaultCardForWorkorder(wo);
        } catch (Exception e) {
            log.error("开工自动建流转卡失败, workorderId={}", workorderId, e);
        }
        // 销售来源工单：发布开工事件，sal 域事务提交后推进订单 CONFIRMED→PRODUCING
        if (wo.getSalesOrderLineId() != null) {
            eventPublisher.publishEvent(new WorkorderStartedEvent(
                    workorderId, wo.getSalesOrderLineId(), wo.getFactoryId()));
        }
        return rows;
    }

    /**
     * 确保工单至少有一张流转卡。已存在则跳过，否则按工单数量建默认卡。
     * 用于追溯链的 CARD 节点——领料投到卡、报工产出到卡、出入库都经卡追溯。
     */
    private void ensureDefaultCardForWorkorder(ProWorkorder wo) {
        com.ruoyi.system.domain.mes.pro.ProCard query = new com.ruoyi.system.domain.mes.pro.ProCard();
        query.setWorkorderId(wo.getWorkorderId());
        List<com.ruoyi.system.domain.mes.pro.ProCard> existing = proCardMapper.selectProCardList(query);
        if (existing != null && !existing.isEmpty()) {
            return; // 已有卡，不重复建
        }
        String cardCode = autoCodeGenerator.genSerialCode("PRO_CARD_CODE", null);
        com.ruoyi.system.domain.mes.pro.ProCard card = new com.ruoyi.system.domain.mes.pro.ProCard();
        card.setFactoryId(wo.getFactoryId());
        card.setCardCode(cardCode);
        card.setWorkorderId(wo.getWorkorderId());
        card.setWorkorderCode(wo.getWorkorderCode());
        card.setWorkorderName(wo.getWorkorderName());
        card.setItemId(wo.getProductId());
        card.setItemCode(wo.getProductCode());
        card.setItemName(wo.getProductName());
        card.setUnitOfMeasure(wo.getUnitOfMeasure());
        card.setUnitName(wo.getUnitName());
        card.setQuantityTransfered(wo.getQuantity() != null ? new BigDecimal(wo.getQuantity().toString()) : BigDecimal.ZERO);
        card.setStatus("ACTIVE");
        card.setCreateBy(SecurityUtils.getUsername());
        card.setCreateTime(DateUtils.getNowDate());
        proCardMapper.insertProCard(card);
        log.info("开工自动建流转卡: workorderId={}, cardCode={}", wo.getWorkorderId(), cardCode);

        // 回填已完成的外协工序（外协收货先于开工建卡的时序）
        advanceCardForCompletedOutsource(card, wo);
    }

    /**
     * 建卡后回填已收货的外协工序：把 currentProcessId 推进到路线中最后一个已完成外协工序。
     * 场景：外协建单→收货 完成在开工建卡之前，卡 currentProcessId 初始为 null，
     * 若不回填，后续首道自制工序报工会被 validateProcessSequence 的"新卡只能报首道"拦截。
     */
    private void advanceCardForCompletedOutsource(com.ruoyi.system.domain.mes.pro.ProCard card, ProWorkorder wo) {
        try {
            if (wo.getRouteProductId() == null) return;
            // 查该工单已收货的外协单
            com.ruoyi.system.domain.mes.wm.WmOutsourceOrder oq = new com.ruoyi.system.domain.mes.wm.WmOutsourceOrder();
            oq.setWorkorderId(wo.getWorkorderId());
            oq.setStatus("RECEIVED");
            List<com.ruoyi.system.domain.mes.wm.WmOutsourceOrder> receivedOrders =
                    wmOutsourceOrderMapper.selectOutsourceOrderList(oq);
            if (receivedOrders == null || receivedOrders.isEmpty()) return;

            // 路线工序顺序
            com.ruoyi.system.domain.mes.pro.ProRouteProduct rp = proRouteProductService
                    .selectProRouteProductByRecordId(wo.getRouteProductId());
            if (rp == null || rp.getRouteId() == null) return;
            List<com.ruoyi.system.domain.mes.pro.ProRouteProcess> rps =
                    proRouteProcessService.selectProRouteProcessByRouteId(rp.getRouteId());
            if (rps == null || rps.isEmpty()) return;

            // 在路线顺序中找最后一个已收货外协单覆盖的工序位置
            java.util.Set<Long> receivedProcessIds = receivedOrders.stream()
                    .map(com.ruoyi.system.domain.mes.wm.WmOutsourceOrder::getProcessId)
                    .filter(java.util.Objects::nonNull)
                    .collect(java.util.stream.Collectors.toSet());
            int lastPos = -1;
            for (int i = 0; i < rps.size(); i++) {
                if (receivedProcessIds.contains(rps.get(i).getProcessId())) lastPos = i;
            }
            if (lastPos < 0) return;

            com.ruoyi.system.domain.mes.pro.ProRouteProcess target = rps.get(lastPos);
            com.ruoyi.system.domain.mes.pro.ProCard upd = new com.ruoyi.system.domain.mes.pro.ProCard();
            upd.setCardId(card.getCardId());
            upd.setCurrentProcessId(target.getProcessId());
            upd.setCurrentProcessName(target.getProcessName());
            upd.setUpdateBy(SecurityUtils.getUsername());
            upd.setUpdateTime(DateUtils.getNowDate());
            proCardMapper.updateProCard(upd);
            log.info("建卡回填外协工序: cardId={}, workorderId={}, currentProcessId={}({})",
                    card.getCardId(), wo.getWorkorderId(), target.getProcessId(), target.getProcessName());
        } catch (Exception e) {
            log.error("建卡回填外协工序失败, cardId={}, workorderId={}", card.getCardId(), wo.getWorkorderId(), e);
        }
    }

    /**
     * 取消工单：PREPARE / PRODUCING → CANCEL
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    @Override
    public int cancelWorkorder(Long workorderId)
    {
        return cancelWorkorder(workorderId, null);
    }

    /**
     * 取消工单：PREPARE / PRODUCING → CANCEL，并级联关闭其下加工单、取消采购单
     *
     * @param workorderId 生产工单主键
     * @param reason      取消原因（留痕）
     * @return 结果
     */
    @Override
    public int cancelWorkorder(Long workorderId, String reason)
    {
        // 先锁后事务（AGENTS.md 红线）：cancel 内部调用 wmIssueHeaderService.cancel/releaseAllocation
        // 会再取各自 Redis 锁并开内部 TransactionTemplate（REQUIRED 加入外层事务），
        // 外层必须先拿锁再开事务，避免 DB 连接跨 Redis 锁等待、锁先于事务提交释放导致并发丢失更新。
        TransactionTemplate tt = new TransactionTemplate(txManager);
        tt.setTimeout(30);
        return lockTemplate.execute("pro:workorder:cancel:" + workorderId,
                () -> tt.execute(status -> doCancelWorkorder(workorderId, reason)));
    }

    private int doCancelWorkorder(Long workorderId, String reason)
    {
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) throw new ServiceException("工单不存在");
        if (!"PREPARE".equals(wo.getStatus()) && !"PRODUCING".equals(wo.getStatus())) {
            throw new ServiceException("只有待生产或生产中的工单才能取消，当前状态：" + wo.getStatus());
        }
        String cancelReason = StringUtils.isEmpty(reason) ? "工单取消" : reason.trim();

        // Step 1: 作废工单下所有非终态领料单（ALLOCATED 态会自动恢复预占库存）
        // 已发料(ISSUED/PARTIAL_ISSUED)的不作废（已扣库存，需走退料流程）
        WmIssueHeader issueQuery = new WmIssueHeader();
        issueQuery.setWorkorderId(workorderId);
        List<WmIssueHeader> issues = wmIssueHeaderService.selectWmIssueHeaderList(issueQuery);
        if (issues != null) {
            for (WmIssueHeader issue : issues) {
                String st = issue.getStatus();
                // 草稿/待审核/已下达/已预占 → 作废（cancel 内部对 ALLOCATED 会先恢复库存）
                if (WmIssueConstants.STATUS_DRAFT.equals(st) || WmIssueConstants.STATUS_PENDING.equals(st)
                        || WmIssueConstants.STATUS_APPROVED.equals(st) || WmIssueConstants.STATUS_ALLOCATED.equals(st)
                        || "CONFIRMED".equals(st)) {
                    try {
                        // CONFIRMED 领料单已确认并预占库存，作废前先释放预占
                        if ("CONFIRMED".equals(st)) {
                            wmIssueHeaderService.releaseAllocation(issue.getIssueId());
                        }
                        wmIssueHeaderService.cancel(issue.getIssueId(), "工单取消，关联领料单自动作废");
                    } catch (ServiceException ex) {
                        // 并发场景下领料单可能已被其他请求作废，跳过不阻断工单取消
                    }
                }
            }
        }

        // Step 2: 级联取消该工单下所有非终态排产任务
        proTaskService.cancelByWorkorder(workorderId);

        // Step 2.1 释放该工单剩余备货预占，避免锁定库存泄漏
        stockReservationService.releaseByWorkorder(workorderId);

        // Step 2.2 级联关闭该工单下的加工单（外协单）、取消采购单
        cancelDerivedDocs(workorderId, cancelReason);

        // Step 3: 更新工单状态
        wo.setStatus("CANCEL");
        wo.setRemark(appendCancelReason(wo.getRemark(), cancelReason));
        wo.setUpdateTime(DateUtils.getNowDate());
        wo.setUpdateBy(SecurityUtils.getUsername());
        int rows = qxxProWorkorderMapper.updateProWorkorder(wo);
        // 工单取消 → 关闭剩余跟单任务
        proFollowService.onWorkorderClosed(workorderId);
        return rows;
    }

    /** 取消原因留痕：追加到工单备注，超过列长度时截断，避免超长写库失败 */
    private String appendCancelReason(String remark, String reason)
    {
        String text = "取消原因：" + reason;
        if (StringUtils.isEmpty(remark)) return text;
        String merged = remark + " | " + text;
        return merged.length() > 500 ? merged.substring(0, 500) : merged;
    }

    /**
     * 工单取消级联：加工单（外协单）非终态 → CLOSED，采购单 DRAFT/APPROVED/ORDERED 且未收货 → CANCEL。
     * 已收货/已完成的单据保持原状（涉及库存与结算，需人工处理），仅记录日志。
     */
    private void cancelDerivedDocs(Long workorderId, String reason)
    {
        cancelOutsourceOrders(workorderId, reason);
        cancelPurchaseOrders(workorderId, reason);
    }

    private void cancelOutsourceOrders(Long workorderId, String reason)
    {
        List<com.ruoyi.system.domain.mes.wm.WmOutsourceOrder> orders =
                wmOutsourceOrderMapper.selectByWorkorderId(workorderId);
        if (orders == null || orders.isEmpty()) return;
        for (com.ruoyi.system.domain.mes.wm.WmOutsourceOrder order : orders)
        {
            String st = order.getStatus();
            // 已收货/已关闭为终态，不再重复关闭
            if ("RECEIVED".equals(st) || "CLOSED".equals(st)) continue;
            com.ruoyi.system.domain.mes.wm.WmOutsourceOrder patch =
                    new com.ruoyi.system.domain.mes.wm.WmOutsourceOrder();
            patch.setOrderId(order.getOrderId());
            patch.setStatus("CLOSED");
            patch.setRemark("工单取消，加工单自动关闭。原因：" + reason);
            patch.setUpdateBy(SecurityUtils.getUsername());
            patch.setUpdateTime(DateUtils.getNowDate());
            wmOutsourceOrderMapper.updateOutsourceOrder(patch);
        }
    }

    private void cancelPurchaseOrders(Long workorderId, String reason)
    {
        com.ruoyi.system.domain.mes.pur.PurOrder query = new com.ruoyi.system.domain.mes.pur.PurOrder();
        query.setWorkorderId(workorderId);
        List<com.ruoyi.system.domain.mes.pur.vo.PurOrderVO> orders = purOrderMapper.selectPurOrderList(query);
        if (orders == null || orders.isEmpty()) return;
        for (com.ruoyi.system.domain.mes.pur.vo.PurOrderVO order : orders)
        {
            String st = order.getStatus();
            // 仅草稿/已审批/已下单可取消；收货中/已收货/已关闭/已取消不动
            if (!com.ruoyi.common.enums.PurOrderStatus.DRAFT.is(st)
                    && !com.ruoyi.common.enums.PurOrderStatus.APPROVED.is(st)
                    && !com.ruoyi.common.enums.PurOrderStatus.ORDERED.is(st)) continue;
            com.ruoyi.system.domain.mes.pur.PurOrderLine lineQuery =
                    new com.ruoyi.system.domain.mes.pur.PurOrderLine();
            lineQuery.setOrderId(order.getOrderId());
            List<com.ruoyi.system.domain.mes.pur.PurOrderLine> lines = purOrderLineService.selectPurOrderLineList(lineQuery);
            // 已有收货记录时不能取消（会破坏库存/结算），跳过并记录
            boolean received = lines != null && lines.stream().anyMatch(l ->
                    l.getQuantityReceived() != null
                            && l.getQuantityReceived().compareTo(java.math.BigDecimal.ZERO) > 0);
            if (received)
            {
                log.warn("工单取消级联采购单跳过(已有收货), workorderId={}, orderId={}", workorderId, order.getOrderId());
                continue;
            }
            order.setStatus(com.ruoyi.common.enums.PurOrderStatus.CANCEL.getCode());
            order.setCancelReason("工单取消，采购单自动取消。原因：" + reason);
            order.setCancelTime(DateUtils.getNowDate());
            order.setCancelBy(SecurityUtils.getUsername());
            order.setUpdateTime(DateUtils.getNowDate());
            order.setUpdateBy(SecurityUtils.getUsername());
            purOrderMapper.updatePurOrder(order);
            if (lines != null)
            {
                for (com.ruoyi.system.domain.mes.pur.PurOrderLine line : lines)
                {
                    line.setStatus(com.ruoyi.common.enums.PurOrderStatus.CANCEL.getCode());
                    line.setCancelReason("工单取消，采购单自动取消");
                    line.setCloseTime(DateUtils.getNowDate());
                    line.setUpdateTime(DateUtils.getNowDate());
                    line.setUpdateBy(SecurityUtils.getUsername());
                    purOrderLineService.updatePurOrderLine(line);
                }
            }
        }
    }

    /**
     * 物料齐套检查（实时计算，不持久化）
     * 读取工单 BOM → 实时查询 wm 库存 → 返回每行物料的供需情况
     *
     * @param workorderId 生产工单主键
     * @return 齐套检查结果列表
     */
    @Override
    public List<Map<String, Object>> checkMaterialReadiness(Long workorderId)
    {
        // 1. 获取工单 BOM 物料清单
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) throw new ServiceException("工单不存在");
        List<ProWorkorderBom> bomList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        // 无 BOM 不再拦截：支持无物料清单的工单（如成品直接采购/委外），返回空清单即可
        if (bomList == null || bomList.isEmpty()) {
            return new ArrayList<>();
        }

        // 2. 本工单已备料量（领料单 ALLOCATED/PARTIAL_ISSUED/ISSUED）—— 预占/出库时已扣
        //    quantity_available，齐套计算需加回，否则发料后永远显示缺料
        // 3. 一次性批量加载所有 BOM 物料的库存，消除逐物料 N+1（factory_id 由拦截器注入）
        List<Long> bomItemIds = new ArrayList<>();
        for (ProWorkorderBom bom : bomList) {
            if (bom.getItemId() != null) bomItemIds.add(bom.getItemId());
        }
        Map<Long, MdItem> items = mesQuantityService.loadItems(bomItemIds);
        Map<Long, BigDecimal> availableByItem = sumAvailableByItemIds(bomItemIds, items);
        Map<Long, BigDecimal> lockedByItem = sumLockedByItemIds(bomItemIds, items);
        Map<Long, BigDecimal> issueReserved = sumReservedByItem(workorderId, items);
        Map<Long, BigDecimal> reservationReserved = sumWorkorderReservations(workorderId);

        List<Map<String, Object>> result = new ArrayList<>();
        boolean allSufficient = true;

        for (ProWorkorderBom bom : bomList) {
            MdItem item = items.get(bom.getItemId());
            // 需求：按用量方式 + 损耗率计算，再折算到库存基准单位（物料主单位）
            BigDecimal requiredBiz = mesQuantityService.requiredTotalQty(bom, wo.getQuantity());
            BigDecimal required = mesQuantityService.toBaseQty(requiredBiz, bom.getUnitOfMeasure(), item);

            BigDecimal availableTotal = availableByItem.getOrDefault(bom.getItemId(), BigDecimal.ZERO);
            BigDecimal reserved = issueReserved.getOrDefault(bom.getItemId(), BigDecimal.ZERO)
                    .add(reservationReserved.getOrDefault(bom.getItemId(), BigDecimal.ZERO));
            BigDecimal effectiveQty = availableTotal.add(reserved);
            boolean sufficient = effectiveQty.compareTo(required) >= 0;

            Map<String, Object> row = new HashMap<>();
            row.put("lineId", bom.getLineId());
            row.put("itemId", bom.getItemId());
            row.put("itemCode", bom.getItemCode());
            row.put("itemName", bom.getItemName());
            row.put("unitName", item != null ? item.getUnitName() : bom.getUnitName());
            row.put("bomUnitName", bom.getUnitName());
            row.put("bomRequiredQty", requiredBiz);
            row.put("quantityMode", bom.getQuantityMode());
            row.put("bomSource", bom.getBomSource());
            row.put("requiredQty", required);
            row.put("availableQty", availableTotal);
            row.put("lockedQty", lockedByItem.getOrDefault(bom.getItemId(), BigDecimal.ZERO));
            row.put("reservedForOrder", reserved);
            row.put("workorderReservedQty", reservationReserved.getOrDefault(bom.getItemId(), BigDecimal.ZERO));
            row.put("effectiveQty", effectiveQty);
            row.put("sufficient", sufficient);
            row.put("shortageQty", sufficient ? BigDecimal.ZERO : required.subtract(effectiveQty));
            result.add(row);

            if (!sufficient) {
                allSufficient = false;
            }
        }

        return result;
    }

    /**
     * 汇总本工单领料单中已为各物料备好的数量（按 itemId 聚合）
     *
     * <p>只统计状态 ∈ {ALLOCATED, PARTIAL_ISSUED, ISSUED} 的领料单：这三种状态下，
     * 对应 quantity_available 均已被（预占或出库冻结）扣除，料已为工单备好，
     * 齐套分析需将其加回，否则发料后会持续误报缺料。</p>
     *
     * @param workorderId 生产工单主键
     * @param items 物料主数据（用于单位折算）
     * @return itemId → 已备料量（库存基准单位）
     */
    private Map<Long, BigDecimal> sumReservedByItem(Long workorderId, Map<Long, MdItem> items)
    {
        Map<Long, BigDecimal> reservedByItem = new HashMap<>();
        WmIssueHeader hQuery = new WmIssueHeader();
        hQuery.setWorkorderId(workorderId);
        List<WmIssueHeader> headers = wmIssueHeaderService.selectWmIssueHeaderList(hQuery);

        // 仅统计已预占/已发料的领料单（草稿、待审、已下达未预占的不算备好）
        List<Long> issueIds = new ArrayList<>();
        for (WmIssueHeader h : headers) {
            String st = h.getStatus();
            if (WmIssueConstants.STATUS_ALLOCATED.equals(st)
                    || WmIssueConstants.STATUS_PARTIAL_ISSUED.equals(st)
                    || WmIssueConstants.STATUS_ISSUED.equals(st)) {
                issueIds.add(h.getIssueId());
            }
        }
        if (issueIds.isEmpty()) {
            return reservedByItem;
        }

        // 按物料聚合领料数量（quantity_issue：应发量；预占/出库态下等于已备好量）
        // 批量查明细，避免按单循环 N+1
        for (WmIssueLine line : wmIssueLineMapper.selectByIssueIds(issueIds))
        {
            BigDecimal qty = line.getQuantityIssue() != null ? line.getQuantityIssue() : BigDecimal.ZERO;
            // 领料行可能按业务单位（吨/卷）记录，统一折算到库存基准单位后再汇总
            BigDecimal baseQty = mesQuantityService.toBaseQty(qty, line.getUnitOfMeasure(), items.get(line.getItemId()));
            reservedByItem.merge(line.getItemId(), baseQty, BigDecimal::add);
        }
        return reservedByItem;
    }

    /**
     * 按 itemId 集合汇总可用库存 quantity_available（批量查询，消除齐套分析 N+1）。
     *
     * @param itemIds 物料ID集合
     * @param items 物料主数据（用于单位折算）
     * @return itemId → 可用库存合计（库存基准单位）
     */
    private Map<Long, BigDecimal> sumAvailableByItemIds(List<Long> itemIds, Map<Long, MdItem> items)
    {
        Map<Long, BigDecimal> availableByItem = new HashMap<>();
        if (itemIds == null || itemIds.isEmpty()) return availableByItem;
        List<WmMaterialStock> stocks = wmMaterialStockMapper.selectByItemIds(itemIds);
        if (stocks == null) return availableByItem;
        for (WmMaterialStock stock : stocks) {
            if (stock.getItemId() == null || stock.getQuantityAvailable() == null) continue;
            // 历史库存可能按辅助单位记录，先折算到物料主单位再汇总
            BigDecimal baseQty = mesQuantityService.toBaseQty(
                    stock.getQuantityAvailable(), stock.getUnitOfMeasure(), items.get(stock.getItemId()));
            availableByItem.merge(stock.getItemId(), baseQty, BigDecimal::add);
        }
        return availableByItem;
    }

    /** 按 itemId 集合汇总锁定量 quantity_locked（库存总锁，含其他工单占用） */
    private Map<Long, BigDecimal> sumLockedByItemIds(List<Long> itemIds, Map<Long, MdItem> items)
    {
        Map<Long, BigDecimal> lockedByItem = new HashMap<>();
        if (itemIds == null || itemIds.isEmpty()) return lockedByItem;
        List<WmMaterialStock> stocks = wmMaterialStockMapper.selectByItemIds(itemIds);
        if (stocks == null) return lockedByItem;
        for (WmMaterialStock stock : stocks) {
            if (stock.getItemId() == null || stock.getQuantityLocked() == null) continue;
            BigDecimal baseQty = mesQuantityService.toBaseQty(
                    stock.getQuantityLocked(), stock.getUnitOfMeasure(), items.get(stock.getItemId()));
            lockedByItem.merge(stock.getItemId(), baseQty, BigDecimal::add);
        }
        return lockedByItem;
    }

    /** 汇总本工单仍有效的预占量（备货占用） */
    private Map<Long, BigDecimal> sumWorkorderReservations(Long workorderId)
    {
        Map<Long, BigDecimal> reserved = new HashMap<>();
        com.ruoyi.system.domain.mes.wm.WmStockReservation q =
                new com.ruoyi.system.domain.mes.wm.WmStockReservation();
        q.setWorkorderId(workorderId);
        for (com.ruoyi.system.domain.mes.wm.WmStockReservation r : stockReservationService.selectList(q)) {
            String st = r.getStatus();
            boolean active = "OPEN".equals(st) || "PARTIAL".equals(st) || "RESERVED".equals(st);
            if (active && r.getItemId() != null && r.getReservedQty() != null) {
                reserved.merge(r.getItemId(), r.getReservedQty(), BigDecimal::add);
            }
        }
        return reserved;
    }

    /**
     * 加载工单下全部排产任务，按 processId 索引（消除逐工序任务查询 N+1）。
     */
    private Map<Long, ProTask> loadWorkorderTasksByProcess(Long workorderId)
    {
        Map<Long, ProTask> taskByProcess = new HashMap<>();
        ProTask q = new ProTask();
        q.setWorkorderId(workorderId);
        List<ProTask> tasks = proTaskService.selectProTaskList(q);
        if (tasks != null) {
            for (ProTask t : tasks) {
                if (t.getProcessId() != null) taskByProcess.putIfAbsent(t.getProcessId(), t);
            }
        }
        return taskByProcess;
    }

    /**
     * 加载工单下已有领料单的幂等键集合（消除逐工序查询 N+1）。
     * taskIds 用于有排产任务的工序；processIds 用于未排产（task_id 为空）时按工序去重，
     * 防止"一键生成"在排产前建单、"开工检查"在排产后再建单导致重复。
     */
    private void loadIssuedKeys(Long workorderId, Set<Long> taskIds, Set<Long> processIds)
    {
        WmIssueHeader q = new WmIssueHeader();
        q.setWorkorderId(workorderId);
        List<WmIssueHeader> headers = wmIssueHeaderService.selectWmIssueHeaderList(q);
        if (headers != null) {
            for (WmIssueHeader h : headers) {
                if (WmIssueConstants.isTerminal(h.getStatus())) continue;
                if (h.getTaskId() != null) taskIds.add(h.getTaskId());
                // 无工序的「产品级备料单」用 0 作为幂等哨兵
                processIds.add(h.getProcessId() != null ? h.getProcessId() : 0L);
            }
        }
    }

    /**
     * 按 templateId 集合批量加载参数模板（空集合返回空 Map，factory_id 由拦截器注入）。
     */
    private Map<Long, ProParamTemplate> loadTemplatesByIds(List<Long> templateIds)
    {
        Map<Long, ProParamTemplate> map = new HashMap<>();
        if (templateIds == null || templateIds.isEmpty()) return map;
        List<ProParamTemplate> list = proParamTemplateMapper.selectByTemplateIds(templateIds);
        if (list != null) for (ProParamTemplate t : list) map.put(t.getTemplateId(), t);
        return map;
    }

    /**
     * 按 processId 集合批量加载工序（空集合返回空 Map，factory_id 由拦截器注入）。
     */
    private Map<Long, ProProcess> loadProcessesByIds(Set<Long> processIds)
    {
        Map<Long, ProProcess> map = new HashMap<>();
        if (processIds == null || processIds.isEmpty()) return map;
        List<ProProcess> list = proProcessMapper.selectByProcessIds(processIds);
        if (list != null) for (ProProcess p : list) map.put(p.getProcessId(), p);
        return map;
    }

    /**
     * 开工前检查 + 自动生成领料单 + 开工（事务性）
     * 四步：物料齐套检查 → 排产检查 → 按工序生成领料单 → 开工
     * 物料是硬约束（FAIL必短路）；排产是软约束，forceSchedule=true 可豁免（记变更记录）
     *
     * @param workorderId 生产工单主键
     * @param forceSchedule 排产FAIL时是否豁免开工
     * @param overrideReason 豁免理由（forceSchedule=true且排产FAIL时必填）
     * @return 每步检查结果列表 [{step, stepName, status:PASS/FAIL/SKIP/OVERRIDE, message, details}]
     */
    @Override
    public List<Map<String, Object>> preStartCheck(Long workorderId, boolean forceSchedule, String overrideReason)
    {
        // 同时持有 doc-gen 锁，与齐套看板"一键生成"(generateDocuments)互斥，
        // 防止两路径在排产前后分别执行导致同工单同工序重复建领料单（task_id 一空一非空穿透幂等）。
        // 锁顺序 start → doc-gen：generateDocuments 只持有 doc-gen，不会反向等 start，无死锁。
        return lockTemplate.execute("pro:workorder:start:" + workorderId, () ->
            lockTemplate.execute("pro:workorder:doc-gen:" + workorderId, () -> {
                TransactionTemplate tt = new TransactionTemplate(txManager);
                tt.setTimeout(30);
                return tt.execute(status -> doPreStartCheck(workorderId, forceSchedule, overrideReason));
            })
        );
    }

    private List<Map<String, Object>> doPreStartCheck(Long workorderId, boolean forceSchedule, String overrideReason)
    {
        ProWorkorder wo = selectProWorkorderByWorkorderId(workorderId);
        if (wo == null)
        {
            throw new ServiceException("工单不存在");
        }
        List<Map<String, Object>> steps = new ArrayList<>();

        // Step 1: 物料齐套检查（只读，物料是硬约束，不豁免）
        Map<String, Object> step1 = doMaterialCheck(workorderId);
        steps.add(step1);
        if ("FAIL".equals(step1.get("status")))
        {
            addSkipSteps(steps, 2, 4);
            return steps;
        }

        // Step 2: 排产检查。完全未排产可填理由豁免（急单事后补排）；厂内工序未指派机台为硬约束，不可豁免
        Map<String, Object> step2 = doSchedulingCheck(wo);
        boolean schedulable = "FAIL".equals(step2.get("status")) && forceSchedule
                && Boolean.TRUE.equals(step2.get("overridable"));
        if (schedulable)
        {
            step2 = overrideSchedulingStep(wo, step2, overrideReason);
        }
        steps.add(step2);
        if ("FAIL".equals(step2.get("status")))
        {
            addSkipSteps(steps, 3, 4);
            return steps;
        }

        // Step 3: 按工序生成领料单
        Map<String, Object> step3 = doGenerateIssueOrders(wo);
        steps.add(step3);
        if ("FAIL".equals(step3.get("status")))
        {
            addSkipStep(steps, 4);
            return steps;
        }

        // Step 4: 开工
        steps.add(doStartProduction(workorderId));

        return steps;
    }

    /** 排产检查FAIL时的豁免处理：校验理由 → 标记OVERRIDE → 写工单变更记录（与主流程同事务） */
    private Map<String, Object> overrideSchedulingStep(ProWorkorder wo, Map<String, Object> step, String reason)
    {
        if (StringUtils.isEmpty(reason))
        {
            step.put("message", step.get("message") + "；豁免开工需填写豁免理由");
            return step; // 理由为空则保持 FAIL，不豁免
        }
        step.put("status", "OVERRIDE");
        step.put("message", step.get("message") + "（已豁免开工，理由：" + reason + "）");
        createChange(wo.getWorkorderId(), "OVERRIDE_START", "scheduling", "FAIL", "OVERRIDE", reason);
        return step;
    }

    /** Step 1: 物料齐套检查 */
    private Map<String, Object> doMaterialCheck(Long workorderId)
    {
        Map<String, Object> step = new HashMap<>();
        step.put("step", 1);
        step.put("stepName", "物料齐套检查");
        try
        {
            List<Map<String, Object>> rows = checkMaterialReadiness(workorderId);
            if (rows.isEmpty())
            {
                // 无 BOM 工单不做齐套校验（允许成品采购/无物料需求直接开工）
                step.put("status", "PASS");
                step.put("message", "工单无物料清单（BOM），无需齐套检查，可直接开工");
                step.put("details", rows);
                return step;
            }
            boolean allSufficient = rows.stream().allMatch(r -> Boolean.TRUE.equals(r.get("sufficient")));
            step.put("status", allSufficient ? "PASS" : "FAIL");
            step.put("message", allSufficient ? "所有物料齐套，可以开工" : "存在缺料物料，暂不可开工");
            step.put("details", rows);
        }
        catch (ServiceException e)
        {
            step.put("status", "FAIL");
            step.put("message", e.getMessage());
            step.put("details", new ArrayList<>());
        }
        return step;
    }

    /** Step 2: 排产检查 — 逐道工序确认已排产；厂内工序须指派有效机台，外协工序用外厂机器只显示厂商不校验机台 */
    private Map<String, Object> doSchedulingCheck(ProWorkorder wo)
    {
        Map<String, Object> step = new HashMap<>();
        step.put("step", 2);
        step.put("stepName", "排产检查");

        ProRouteProduct rp = wo.getRouteProductId() != null
                ? proRouteProductService.selectProRouteProductByRecordId(wo.getRouteProductId()) : null;
        if (rp == null) return schedulingFail(step, "工单未关联工艺路线，无法进行排产检查", false);

        List<ProRouteProcess> routeProcesses = proRouteProcessService.selectProRouteProcessByRouteId(rp.getRouteId());
        if (routeProcesses == null || routeProcesses.isEmpty())
            return schedulingFail(step, "工艺路线下无工序定义", false);

        // 逐道工序执行方式明细：外协→厂商 / 厂内→机台 / 未排产
        List<Map<String, Object>> rows = proTaskService.listProcessExecutionRows(wo.getWorkorderId(), routeProcesses);
        step.put("details", rows);

        List<String> pendingMachine = execNames(rows, ProConstants.EXEC_TYPE_INHOUSE, false);
        List<String> unscheduled = execNames(rows, ProConstants.EXEC_TYPE_UNSCHEDULED, false);
        // 厂内工序无机台是硬约束：即使同时存在未排产工序，也不可豁免（豁免后下发仍会被机台闸门拒绝）
        if (!pendingMachine.isEmpty())
        {
            String msg = "以下厂内工序尚未指派机台，请先在甘特排产中指派机台后再开工：" + String.join("、", pendingMachine);
            if (!unscheduled.isEmpty())
                msg += "；另有工序尚未排产：" + String.join("、", unscheduled);
            return schedulingFail(step, msg, false);
        }
        if (!unscheduled.isEmpty())
            return schedulingFail(step, "以下工序尚未排产，请先进行排产操作：" + String.join("、", unscheduled), true);
        // 负责人是硬约束（与甘特单任务下发、批量下发同口径，仅厂内任务）：无负责人豁免后开工仍会被拦
        // 外协 VENDOR 任务没有内部负责人指派入口，不在此列（质检待办按报工人/判定人兜底）
        List<String> missingLeader = execNamesByLeader(rows, false);
        if (!missingLeader.isEmpty())
            return schedulingFail(step, "以下工序任务尚未指定负责人，请先在甘特排产任务弹窗指派负责人后再开工："
                    + String.join("、", missingLeader), false);

        long outsourceCount = rows.stream().filter(r -> ProConstants.EXEC_TYPE_OUTSOURCE.equals(r.get("execType"))).count();
        long noWsCount = rows.stream().filter(r -> ProConstants.EXEC_TYPE_NO_WORKSTATION.equals(r.get("execType"))).count();
        step.put("status", "PASS");
        step.put("overridable", false);
        step.put("message", "所有工序已排产并落实执行方式（共" + rows.size() + "道工序，其中外协" + outsourceCount
                + "道、免机台" + noWsCount + "道）");
        return step;
    }

    /** 排产检查失败：overridable=true 表示可填理由豁免（仅用于完全未排产的急单），厂内无机台为硬性拦截不可豁免 */
    private Map<String, Object> schedulingFail(Map<String, Object> step, String message, boolean overridable)
    {
        step.put("status", "FAIL");
        step.put("overridable", overridable);
        step.put("message", message);
        if (!step.containsKey("details")) step.put("details", new ArrayList<>());
        return step;
    }

    /** 取指定执行类型、且按 assigned 过滤后的工序名（assigned=false 取未落实：未排产 / 厂内待指派机台） */
    private List<String> execNames(List<Map<String, Object>> rows, String execType, boolean assigned)
    {
        List<String> names = new ArrayList<>();
        for (Map<String, Object> r : rows)
            if (execType.equals(r.get("execType")) && Boolean.TRUE.equals(r.get("assigned")) == assigned)
                names.add(String.valueOf(r.get("processName")));
        return names;
    }

    /** 按负责人落实标志取工序名（仅厂内行；外协 VENDOR 豁免，未排产行到达此方法前已提前返回） */
    private List<String> execNamesByLeader(List<Map<String, Object>> rows, boolean leaderAssigned)
    {
        List<String> names = new ArrayList<>();
        for (Map<String, Object> r : rows)
        {
            if (ProConstants.EXEC_TYPE_OUTSOURCE.equals(r.get("execType"))) continue;
            if (Boolean.TRUE.equals(r.get("leaderAssigned")) == leaderAssigned)
                names.add(String.valueOf(r.get("processName")));
        }
        return names;
    }

    /** Step 3: 按工序分组生成领料单 — 一个工序一张领料单，无物料消耗的工序跳过 */
    private Map<String, Object> doGenerateIssueOrders(ProWorkorder wo)
    {
        Map<String, Object> step = new HashMap<>();
        step.put("step", 3);
        step.put("stepName", "生成领料单");

        // 获取工单 BOM
        List<ProWorkorderBom> bomList = proWorkorderBomService.selectProWorkorderBomByWorkorderId(wo.getWorkorderId());
        if (bomList == null || bomList.isEmpty())
        {
            // 无 BOM 工单没有物料需求，跳过领料单生成，不阻断开工
            step.put("status", "PASS");
            step.put("message", "工单无物料清单（BOM），无需生成领料单");
            step.put("details", new ArrayList<>());
            return step;
        }

        Map<Long, MdItem> items = mesQuantityService.loadItems(
                bomList.stream().map(ProWorkorderBom::getItemId).filter(Objects::nonNull).collect(Collectors.toList()));

        // 按 processId 分组
        Map<Long, List<ProWorkorderBom>> grouped = new LinkedHashMap<>();
        for (ProWorkorderBom bom : bomList)
        {
            Long pid = bom.getProcessId() != null ? bom.getProcessId() : 0L;
            grouped.computeIfAbsent(pid, k -> new ArrayList<>()).add(bom);
        }

        // 外协工序索引：is_outsource=1 的工序走外协发料单，不发厂内领料单
        Map<Long, ProRouteProcess> outsourceMap = outsourceIssueHelper.resolveOutsourceProcessMap(wo);

        // 找到默认仓库
        Long defaultWarehouseId = findDefaultWarehouse(wo.getFactoryId());

        // 一次性加载该工单的全部排产任务（按 processId 分组），消除逐工序任务查询 N+1
        Map<Long, ProTask> taskByProcess = loadWorkorderTasksByProcess(wo.getWorkorderId());
        // 一次性加载该工单已有领料单的幂等键（taskIds + processIds），消除逐工序查询 N+1
        Set<Long> issuedTaskIds = new HashSet<>();
        Set<Long> issuedProcessIds = new HashSet<>();
        loadIssuedKeys(wo.getWorkorderId(), issuedTaskIds, issuedProcessIds);

        List<Map<String, Object>> generatedIssues = new ArrayList<>();
        int internalCreated = 0;
        int outsourceCreated = 0;
        int skippedCount = 0;

        for (Map.Entry<Long, List<ProWorkorderBom>> entry : grouped.entrySet())
        {
            Long processId = entry.getKey();
            List<ProWorkorderBom> processBoms = entry.getValue();

            // processId=0 表示 BOM 行未关联工序（产品级原料/辅料）→ 生成一张「产品级备料单」
            boolean productLevel = (processId == 0L);
            String processName = productLevel ? "产品级原料" : processBoms.get(0).getProcessName();
            ProRouteProcess outsourceRp = productLevel ? null : outsourceMap.get(processId);

            if (outsourceRp != null)
            {
                // 外协工序：物料走外协发料单（qxx_wm_outsource_order），幂等
                String outsourceCode = outsourceIssueHelper.issueOutsourceForProcess(wo, outsourceRp, processBoms, defaultWarehouseId);
                if (outsourceCode != null) outsourceCreated++;
                Map<String, Object> info = new HashMap<>();
                info.put("docType", "OUTSOURCE");
                info.put("processId", processId);
                info.put("processName", processName);
                info.put("vendorName", outsourceRp.getVendorName());
                info.put("orderCode", outsourceCode);
                info.put("lineCount", processBoms.size());
                info.put("created", outsourceCode != null);
                generatedIssues.add(info);
                continue;
            }

            // 厂内工序：生成生产领料单（产品级原料也走此分支，但无 task/工序）
            ProTask task = productLevel ? null : taskByProcess.get(processId);
            String processCode = (task != null) ? task.getProcessCode() : null;

            // 幂等检查：该工单+工序已有非终态领料单则跳过
            //   有 task 时按 taskId 去重；无 task（未排产）时按 processId 去重，
            //   防止与齐套看板"一键生成"路径在排产前后分别建单造成重复
            boolean alreadyIssued = (task != null && issuedTaskIds.contains(task.getTaskId()))
                    || issuedProcessIds.contains(processId);
            if (alreadyIssued)
            {
                skippedCount++;
                continue;
            }

            // 生成领料单编码：LL + 日期 + 序号
            String issueCode = generateIssueCode();

            // 创建领料单头
            WmIssueHeader header = new WmIssueHeader();
            header.setFactoryId(wo.getFactoryId());
            header.setIssueCode(issueCode);
            header.setIssueName(wo.getWorkorderName() + "-" + (processName != null ? processName : "工序" + processId));
            header.setIssueType("PRODUCE");
            header.setWorkorderId(wo.getWorkorderId());
            header.setWorkorderCode(wo.getWorkorderCode());
            header.setWorkorderName(wo.getWorkorderName());
            header.setProcessId(productLevel ? null : processId);
            header.setProcessName(processName);
            if (task != null)
            {
                header.setTaskId(task.getTaskId());
                header.setTaskCode(task.getTaskCode());
                header.setWorkstationId(task.getWorkstationId());
                header.setWorkstationCode(task.getWorkstationCode());
                header.setWorkstationName(task.getWorkstationName());
            }
            header.setWarehouseId(defaultWarehouseId);
            header.setStatus("DRAFT");
            header.setIssueDate(new Date());
            wmIssueHeaderService.insertWmIssueHeader(header);

            // 创建领料单行
            BigDecimal totalQty = BigDecimal.ZERO;
            for (ProWorkorderBom bom : processBoms)
            {
                WmIssueLine line = new WmIssueLine();
                line.setIssueId(header.getIssueId());
                line.setFactoryId(wo.getFactoryId());
                line.setItemId(bom.getItemId());
                line.setItemCode(bom.getItemCode());
                line.setItemName(bom.getItemName());
                line.setItemSpc(bom.getItemSpc());
                MdItem lineItem = items.get(bom.getItemId());
                BigDecimal qtyBase = mesQuantityService.toBaseQty(
                        mesQuantityService.requiredTotalQty(bom, wo.getQuantity()), bom.getUnitOfMeasure(), lineItem);
                line.setUnitOfMeasure(lineItem != null ? lineItem.getUnitOfMeasure() : bom.getUnitOfMeasure());
                line.setUnitName(lineItem != null ? lineItem.getUnitName() : bom.getUnitName());
                line.setQuantityIssue(qtyBase);
                line.setProcessId(productLevel ? null : processId);
                line.setProcessCode(processCode);
                line.setProcessName(processName);
                line.setWarehouseId(defaultWarehouseId);
                wmIssueLineService.insertWmIssueLine(line);

                BigDecimal lineQty = qtyBase;
                totalQty = totalQty.add(lineQty);
            }

            // 更新领料单总数量
            header.setQuantityTotal(totalQty);
            wmIssueHeaderService.updateWmIssueHeader(header);

            Map<String, Object> issueInfo = new HashMap<>();
            issueInfo.put("docType", "ISSUE");
            issueInfo.put("issueId", header.getIssueId());
            issueInfo.put("issueCode", issueCode);
            issueInfo.put("processId", processId);
            issueInfo.put("processCode", processCode);
            issueInfo.put("processName", processName);
            issueInfo.put("lineCount", processBoms.size());
            issueInfo.put("taskId", task != null ? task.getTaskId() : null);
            generatedIssues.add(issueInfo);
            internalCreated++;
        }

        // 构建 message
        StringBuilder msg = new StringBuilder();
        msg.append("已生成 ").append(internalCreated).append(" 张领料单");
        if (outsourceCreated > 0)
            msg.append("、").append(outsourceCreated).append(" 张外协领料单");
        if (skippedCount > 0)
            msg.append("，").append(skippedCount).append(" 个工序已存在单据/无工序关联已跳过");

        step.put("status", "PASS");
        step.put("message", msg.toString());
        step.put("details", generatedIssues);
        return step;
    }

    /** Step 4: 开工 */
    private Map<String, Object> doStartProduction(Long workorderId)
    {
        Map<String, Object> step = new HashMap<>();
        step.put("step", 4);
        step.put("stepName", "确认开工");
        try
        {
            startProduction(workorderId);
            step.put("status", "PASS");
            step.put("message", "工单已开工，状态已变更为「生产中」");
        }
        catch (ServiceException e)
        {
            step.put("status", "FAIL");
            step.put("message", e.getMessage());
        }
        step.put("details", new ArrayList<>());
        return step;
    }

    /** 查找工厂的默认仓库，找不到则返回 1 */
    private Long findDefaultWarehouse(Long factoryId)
    {
        WmWarehouse query = new WmWarehouse();
        if (factoryId != null) query.setFactoryId(factoryId);
        List<WmWarehouse> warehouses = wmWarehouseService.selectWmWarehouseList(query);
        if (warehouses != null && !warehouses.isEmpty())
            return warehouses.get(0).getWarehouseId();
        // 兜底：查询所有仓库
        List<WmWarehouse> all = wmWarehouseService.selectWmWarehouseAll();
        if (all != null && !all.isEmpty())
            return all.get(0).getWarehouseId();
        return 1L; // 最终兜底
    }

    /** 生成领料单编码：优先走 AutoCodeGenerator（规则可配置），失败则用 LL+时间戳+随机数兜底 */
    private String generateIssueCode()
    {
        try
        {
            String code = autoCodeGenerator.genSerialCode("ISSUE_CODE", null);
            if (code != null && !code.isEmpty()) return code;
        }
        catch (Exception ignored)
        {
            // 规则未配置时降级为时间戳
        }
        String ts = new java.text.SimpleDateFormat("yyyyMMddHHmmssSSS").format(new Date());
        int rand = (int) (Math.random() * 10000);
        return "LL" + ts.substring(2) + String.format("%04d", rand);
    }

    /** 跳过从 fromStep 到 toStep 的步骤 */
    private void addSkipSteps(List<Map<String, Object>> steps, int fromStep, int toStep)
    {
        String[] names = {"", "物料齐套检查", "排产检查", "生成领料单", "确认开工"};
        for (int i = fromStep; i <= toStep; i++)
        {
            Map<String, Object> s = new HashMap<>();
            s.put("step", i);
            s.put("stepName", names[i]);
            s.put("status", "SKIP");
            s.put("message", "前置步骤未通过，已跳过");
            s.put("details", new ArrayList<>());
            steps.add(s);
        }
    }

    /** 跳过单步 */
    private void addSkipStep(List<Map<String, Object>> steps, int stepNum)
    {
        addSkipSteps(steps, stepNum, stepNum);
    }

    /**
     * 创建生产工单（含BOM和工序参数）+ 可选SKU变体创建
     * 在一个事务中完成：可选变体创建 → 工单头插入 → BOM批量插入 → 工序参数批量插入 → 路线复制 → 变更记录
     *
     * @param workorder 生产工单（含 createSkuVariant/skuCode/skuName 变体控制字段）
     * @param bomList 工单BOM组成列表
     * @param paramList 工单工序参数值列表
     * @return 创建后的生产工单（含workorderId）
     */
    @Override
    @Transactional
    public ProWorkorder createWorkorderWithBom(ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList)
    {
        // 1. 校验工单编码唯一性
        checkWorkorderCodeUnique(workorder);

        // 2. 设置默认值
        if (workorder.getStatus() == null)
            workorder.setStatus("PREPARE");
        if (workorder.getWorkorderType() == null)
            workorder.setWorkorderType("SELF");
        if (workorder.getOrderType() == null)
            workorder.setOrderType(SalOrderType.STANDARD.getCode());
        if (workorder.getOrderSource() == null)
            workorder.setOrderSource("MANUAL");

        // ★ SKU变体创建：用户确认BOM偏离标准后，在提交工单时一并创建变体
        Long originalProductId = workorder.getProductId();
        String originalProductCode = workorder.getProductCode();
        String originalProductName = workorder.getProductName();
        Long skuItemId = null;

        if (Boolean.TRUE.equals(workorder.getCreateSkuVariant())
                && originalProductId != null && originalProductId > 0
                && workorder.getSkuCode() != null && !workorder.getSkuCode().isEmpty())
        {
            skuItemId = createSkuVariantForWorkorder(workorder, originalProductId);
        }

        // 3. 插入工单头
        workorder.setCreateTime(DateUtils.getNowDate());
        workorder.setCreateBy(SecurityUtils.getUsername());
        applyRouteOwnerDefault(workorder);
        fillOwnerSnapshot(workorder);
        qxxProWorkorderMapper.insertProWorkorder(workorder);

        Long workorderId = workorder.getWorkorderId();
        if (workorderId == null)
        {
            throw new ServiceException("工单创建失败：未能获取工单ID");
        }

        // 4. 批量插入BOM行（自动合并产品BOM + 计算用量方式/损耗/基准单位）
        saveWorkorderBomRows(workorder, bomList);

        // 4.1 备货预占：按落库后的 BOM 占用可用库存，缺口保留为 OPEN 需求
        List<ProWorkorderBom> savedBoms = proWorkorderBomService.selectProWorkorderBomByWorkorderId(workorderId);
        stockReservationService.reserveForWorkorder(workorder, savedBoms);

        // 5. 批量插入工序参数行
        if (paramList != null && !paramList.isEmpty())
        {
            for (ProWorkorderParam param : paramList)
            {
                param.setWorkorderId(workorderId);
                if (param.getFactoryId() == null)
                    param.setFactoryId(workorder.getFactoryId());
                proWorkorderParamService.insertProWorkorderParam(param);
            }
        }

        // 6. SKU变体后置处理：复制工艺路线关联 + 回填工单调整值 + 记录变更
        if (skuItemId != null)
        {
            try
            {
                // 6a. 为变体复制父产品的工艺路线关联（含BOM + 参数，L2 标准值）
                proRouteProductService.copyRouteProductForSku(
                        originalProductId, skuItemId,
                        workorder.getSkuCode(), workorder.getSkuName());

                // 6b. ★ 回填工单调整值到变体路线（L3 adjusted → L2 standard）
                applyWorkorderAdjustmentsToSkuRoute(skuItemId, bomList, paramList);

                // 6c. 记录变体创建事件
                createChange(workorderId, "SKU", "productId",
                        String.valueOf(originalProductId),
                        String.valueOf(skuItemId),
                        "BOM偏离标准，自动创建SKU变体: " + workorder.getSkuCode());
            }
            catch (Exception e)
            {
                throw new ServiceException("SKU变体创建失败: " + e.getMessage());
            }
        }

        return workorder;
    }

    /**
     * 为工单创建SKU变体物料
     * ① 新建 MdItem（parent_id=原SPU, item_code=skuCode, 差异字段从工单回填）
     * ② 行业子表 + 批次配置由 MdItemServiceImpl.insertMdItem 自动复制
     * ③ 更新 workorder.productId/productCode/productName 为新的 SKU
     *
     * @param workorder 工单（会被修改 productId/code/name）
     * @param parentItemId 父产品（SPU）itemId
     * @return 新创建的SKU变体 itemId
     */
    private Long createSkuVariantForWorkorder(ProWorkorder workorder, Long parentItemId)
    {
        com.ruoyi.system.domain.mes.md.MdItem parentItem = mdItemService.selectMdItemById(parentItemId);
        if (parentItem == null)
        {
            throw new ServiceException("父产品不存在: itemId=" + parentItemId);
        }

        // 构建变体 MdItem
        com.ruoyi.system.domain.mes.md.MdItem skuItem = new com.ruoyi.system.domain.mes.md.MdItem();
        skuItem.setParentId(parentItemId);
        skuItem.setItemCode(workorder.getSkuCode());
        skuItem.setItemName(workorder.getSkuName() != null ? workorder.getSkuName() : workorder.getSkuCode());
        skuItem.setUnitOfMeasure(parentItem.getUnitOfMeasure());
        skuItem.setUnitName(parentItem.getUnitName());

        // 差异字段：工单调整值覆盖父产品默认值（有值=覆盖，null=继承）
        skuItem.setSpecification(parentItem.getSpecification());
        skuItem.setProductSize(
                workorder.getProductSize() != null ? workorder.getProductSize() : parentItem.getProductSize());
        skuItem.setPrintingReq(
                workorder.getPrintingReq() != null ? workorder.getPrintingReq() : parentItem.getPrintingReq());
        skuItem.setPackageSpec(parentItem.getPackageSpec());

        // 扩展属性：工单带入的 lineAttrs 优先，否则继承父物料 extAttrs
        skuItem.setExtAttrs(workorder.getLineAttrs() != null
                ? new java.util.HashMap<>(workorder.getLineAttrs())
                : (parentItem.getExtAttrs() != null ? new java.util.HashMap<>(parentItem.getExtAttrs()) : null));

        // 默认启用
        skuItem.setEnableFlag("1");
        skuItem.setBatchFlag(parentItem.getBatchFlag());

        // insertMdItem 会自动处理：类型继承 + 扩展属性继承(parentId>0 时)
        mdItemService.insertMdItem(skuItem);
        Long skuItemId = skuItem.getItemId();
        if (skuItemId == null)
        {
            throw new ServiceException("SKU变体创建失败：未能获取物料ID");
        }

        // 复制批次配置（insertMdItem 不处理 batch_config）
        com.ruoyi.system.domain.mes.md.MdItemBatchConfig parentConfig =
                mdItemBatchConfigService.selectMdItemBatchConfigByItemId(parentItemId);
        if (parentConfig != null)
        {
            com.ruoyi.system.domain.mes.md.MdItemBatchConfig skuConfig = new com.ruoyi.system.domain.mes.md.MdItemBatchConfig();
            skuConfig.setItemId(skuItemId);
            skuConfig.setProduceDateFlag(parentConfig.getProduceDateFlag());
            skuConfig.setExpireDateFlag(parentConfig.getExpireDateFlag());
            skuConfig.setRecptDateFlag(parentConfig.getRecptDateFlag());
            skuConfig.setVendorFlag(parentConfig.getVendorFlag());
            skuConfig.setClientFlag(parentConfig.getClientFlag());
            skuConfig.setCoCodeFlag(parentConfig.getCoCodeFlag());
            skuConfig.setPoCodeFlag(parentConfig.getPoCodeFlag());
            skuConfig.setWorkorderFlag(parentConfig.getWorkorderFlag());
            skuConfig.setTaskFlag(parentConfig.getTaskFlag());
            skuConfig.setWorkstationFlag(parentConfig.getWorkstationFlag());
            skuConfig.setToolFlag(parentConfig.getToolFlag());
            skuConfig.setMoldFlag(parentConfig.getMoldFlag());
            skuConfig.setLotNumberFlag(parentConfig.getLotNumberFlag());
            skuConfig.setQualityStatusFlag(parentConfig.getQualityStatusFlag());
            skuConfig.setPaperRollFlag(parentConfig.getPaperRollFlag());
            skuConfig.setPaperWidthFlag(parentConfig.getPaperWidthFlag());
            skuConfig.setInstanceFlag(parentConfig.getInstanceFlag());
            skuConfig.setEnableFlag(parentConfig.getEnableFlag());
            skuConfig.setRemark("从父产品 " + parentItem.getItemCode() + " 复制");
            mdItemBatchConfigService.insertMdItemBatchConfig(skuConfig);
        }

        // 复制标准产品 BOM（qxx_md_product_bom，物料页面"BOM组成"tab 展示用）
        com.ruoyi.system.domain.mes.md.MdProductBom bomQuery = new com.ruoyi.system.domain.mes.md.MdProductBom();
        bomQuery.setItemId(parentItemId);
        List<com.ruoyi.system.domain.mes.md.MdProductBom> parentBoms = mdProductBomService.selectMdProductBomList(bomQuery);
        if (parentBoms != null && !parentBoms.isEmpty()) {
            for (com.ruoyi.system.domain.mes.md.MdProductBom parentBom : parentBoms) {
                com.ruoyi.system.domain.mes.md.MdProductBom skuBom = new com.ruoyi.system.domain.mes.md.MdProductBom();
                skuBom.setItemId(skuItemId);
                skuBom.setBomItemId(parentBom.getBomItemId());
                skuBom.setUnitOfMeasure(parentBom.getUnitOfMeasure());
                skuBom.setQuantity(parentBom.getQuantity());
                skuBom.setScrapRate(parentBom.getScrapRate());
                skuBom.setEnableFlag(parentBom.getEnableFlag());
                skuBom.setRemark("从父产品 " + parentItem.getItemCode() + " 复制");
                skuBom.setCreateTime(DateUtils.getNowDate());
                skuBom.setCreateBy(SecurityUtils.getUsername());
                mdProductBomService.insertMdProductBom(skuBom);
            }
        }

        // 更新 workorder 的产品信息为变体
        workorder.setProductId(skuItemId);
        workorder.setProductCode(skuItem.getItemCode());
        workorder.setProductName(skuItem.getItemName());

        return skuItemId;
    }

    /**
     * 保存工单 BOM：未携带 bomSource 的旧调用自动合并产品 BOM；
     * 计算用量方式 + 损耗后的总用量，并快照单位/换算率与库存基准单位用量。
     */
    private void saveWorkorderBomRows(ProWorkorder workorder, List<ProWorkorderBom> bomList)
    {
        List<ProWorkorderBom> rows = bomList == null ? new ArrayList<>() : new ArrayList<>(bomList);
        if (allRowsWithoutSource(rows)) rows = mergeProductBom(workorder, rows);
        rows = dedupeProductRows(rows);
        if (rows.isEmpty()) return;
        Map<Long, MdItem> items = loadBomItems(rows);
        for (ProWorkorderBom bom : rows) persistBomRow(workorder, bom, items);
    }

    private boolean allRowsWithoutSource(List<ProWorkorderBom> rows)
    {
        for (ProWorkorderBom bom : rows)
        {
            if (StringUtils.isNotEmpty(bom.getBomSource())) return false;
        }
        return true;
    }

    private Map<Long, MdItem> loadBomItems(List<ProWorkorderBom> rows)
    {
        List<Long> ids = new ArrayList<>();
        for (ProWorkorderBom bom : rows)
        {
            if (bom.getItemId() != null) ids.add(bom.getItemId());
        }
        return mesQuantityService.loadItems(ids);
    }

    /**
     * 合并产品 BOM（qxx_md_product_bom）为工单级物料行（processId 为空）。
     * 用户已手工调整过（前端传入 bomSource）时不合并，保留人工结果。
     */
    private List<ProWorkorderBom> mergeProductBom(ProWorkorder workorder, List<ProWorkorderBom> routeRows)
    {
        if (workorder.getProductId() == null) return routeRows;
        MdProductBom q = new MdProductBom();
        q.setItemId(workorder.getProductId());
        q.setEnableFlag("1");
        List<MdProductBom> productBoms = mdProductBomService.selectMdProductBomList(q);
        if (productBoms == null || productBoms.isEmpty()) return routeRows;
        Set<Long> existing = new HashSet<>();
        for (ProWorkorderBom b : routeRows)
        {
            if (b.getItemId() != null) existing.add(b.getItemId());
        }
        List<ProWorkorderBom> merged = new ArrayList<>(routeRows);
        for (MdProductBom pb : productBoms)
        {
            if (pb.getBomItemId() == null || existing.contains(pb.getBomItemId())) continue;
            ProWorkorderBom bom = new ProWorkorderBom();
            bom.setProcessId(null);
            bom.setProcessName("产品级原料");
            bom.setBomSource("PRODUCT");
            bom.setItemId(pb.getBomItemId());
            bom.setItemCode(pb.getBomItemCode());
            bom.setItemName(pb.getBomItemName());
            bom.setItemOrProduct("RAW");
            bom.setUnitOfMeasure(pb.getUnitOfMeasure());
            bom.setQuantity(pb.getQuantity() != null ? pb.getQuantity() : BigDecimal.ZERO);
            bom.setScrapRate(pb.getScrapRate());
            bom.setQuantityMode(MesQuantityService.MODE_PER_UNIT);
            merged.add(bom);
        }
        return merged;
    }

    /** 同一物料同时来自产品BOM与工序BOM时，以工序BOM为准（避免重复计算） */
    private List<ProWorkorderBom> dedupeProductRows(List<ProWorkorderBom> rows)
    {
        Set<Long> processItems = new HashSet<>();
        for (ProWorkorderBom b : rows)
        {
            if (!"PRODUCT".equalsIgnoreCase(b.getBomSource()) && b.getItemId() != null)
                processItems.add(b.getItemId());
        }
        List<ProWorkorderBom> result = new ArrayList<>();
        for (ProWorkorderBom b : rows)
        {
            boolean duplicateProduct = "PRODUCT".equalsIgnoreCase(b.getBomSource())
                    && processItems.contains(b.getItemId());
            if (!duplicateProduct) result.add(b);
        }
        return result;
    }

    private void persistBomRow(ProWorkorder workorder, ProWorkorderBom bom, Map<Long, MdItem> items)
    {
        bom.setWorkorderId(workorder.getWorkorderId());
        if (bom.getFactoryId() == null) bom.setFactoryId(workorder.getFactoryId());
        MdItem item = items.get(bom.getItemId());
        fillUnitSnapshot(bom, item);
        if (StringUtils.isEmpty(bom.getItemCode())) bom.setItemCode("ITEM-" + bom.getItemId());
        if (StringUtils.isEmpty(bom.getItemName())) bom.setItemName(bom.getItemCode());
        if (StringUtils.isEmpty(bom.getItemOrProduct())) bom.setItemOrProduct("RAW");
        if (bom.getQuantity() == null) bom.setQuantity(BigDecimal.ZERO);
        if (StringUtils.isEmpty(bom.getQuantityMode()))
            bom.setQuantityMode(MesQuantityService.MODE_PER_UNIT);
        if (bom.getScrapRate() == null) bom.setScrapRate(BigDecimal.ZERO);
        // 用户显式填写的整单总量优先（人工覆盖）；工单数量为空时不自动计算
        if (bom.getTotalQuantity() == null && workorder.getQuantity() != null)
            bom.setTotalQuantity(mesQuantityService.calcTotalQty(bom, workorder.getQuantity()));
        if (bom.getTotalQuantity() != null)
        {
            // 主数据单位换算缺失时不阻断建单：降级按业务单位数量快照，并记录告警
            try
            {
                bom.setTotalQuantity2(mesQuantityService.toBaseQty(
                        bom.getTotalQuantity(), bom.getUnitOfMeasure(), item));
            }
            catch (ServiceException e)
            {
                bom.setTotalQuantity2(bom.getTotalQuantity());
                log.warn("工单BOM单位换算失败，按业务单位快照: workorderId={}, item={}, msg={}",
                        workorder.getWorkorderId(), bom.getItemCode(), e.getMessage());
            }
        }
        proWorkorderBomService.insertProWorkorderBom(bom);
    }

    private void fillUnitSnapshot(ProWorkorderBom bom, MdItem item)
    {
        if (item == null) return;
        if (StringUtils.isEmpty(bom.getItemCode())) bom.setItemCode(item.getItemCode());
        if (StringUtils.isEmpty(bom.getItemName())) bom.setItemName(item.getItemName());
        if (StringUtils.isEmpty(bom.getUnitOfMeasure()))
        {
            bom.setUnitOfMeasure(item.getUnitOfMeasure());
            bom.setUnitName(item.getUnitName());
        }
        if (StringUtils.isEmpty(bom.getUnitName()))
        {
            bom.setUnitName(mesQuantityService.isAuxUnit(bom.getUnitOfMeasure(), item)
                    ? item.getUnit2Name() : item.getUnitName());
        }
        if (StringUtils.isEmpty(bom.getUnit2()))
        {
            bom.setUnit2(item.getUnit2());
            bom.setUnit2Name(item.getUnit2Name());
        }
        if (bom.getConversionRate() == null) bom.setConversionRate(item.getConversionRate());
    }

    /**
     * 按目标路线实际包含的工序过滤工单 BOM。父产品可同时挂多条工序集合不同的路线，
     * 工单 BOM 只来自开单路线，fan-out 到缺工序的变体路线会产生跨路线孤儿行并触发归属校验；
     * processId 为空的路线级物料不受工序集合限制，保留
     */
    private List<ProWorkorderBom> filterBomByRouteProcesses(List<ProWorkorderBom> bomList, Long routeId)
    {
        List<ProRouteProcess> routeProcesses = proRouteProcessService.selectProRouteProcessByRouteId(routeId);
        Set<Long> routeProcessIds = routeProcesses == null ? new HashSet<>()
                : routeProcesses.stream().map(ProRouteProcess::getProcessId).collect(Collectors.toSet());
        List<ProWorkorderBom> matched = new ArrayList<>();
        for (ProWorkorderBom bom : bomList)
        {
            if (bom.getProcessId() == null || routeProcessIds.contains(bom.getProcessId()))
            {
                matched.add(bom);
            }
        }
        return matched;
    }

    /**
     * 将工单的 BOM 调整和参数调整值回填到变体的路线数据中（L3 → L2）
     * 确保变体路线反映工单的实际差异化配置，而不是简单复制父产品。
     *
     * @param skuItemId 变体物料ID
     * @param bomList 工单 BOM 列表（含调整后的物料和用量）
     * @param paramList 工单工序参数列表（含 adjustedValue）
     */
    private void applyWorkorderAdjustmentsToSkuRoute(Long skuItemId,
            List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList) {
        if (skuItemId == null) return;

        // 1. 查找变体的所有 route_product 记录（由 copyRouteProductForSku 刚创建）
        ProRouteProduct rpQuery = new ProRouteProduct();
        rpQuery.setItemId(skuItemId);
        List<ProRouteProduct> skuRouteProducts = proRouteProductService.selectProRouteProductList(rpQuery);
        if (skuRouteProducts == null || skuRouteProducts.isEmpty()) return;

        // 2. BOM 回填：删除复制来的父产品BOM行，用工单BOM替换
        if (bomList != null && !bomList.isEmpty()) {
            for (ProRouteProduct rp : skuRouteProducts) {
                // 删除刚复制的 BOM 行（product_id = skuItemId, route_id = rp.routeId）
                proRouteProductBomService.deleteByRouteIdAndProductId(rp.getRouteId(), skuItemId);

                // 重新插入工单 BOM 行（L3 → L2）；父产品可能挂多条工序集合不同的路线，
                // 只回填该变体路线实际包含的工序物料，避免跨路线孤儿行
                List<ProWorkorderBom> routeBomList = filterBomByRouteProcesses(bomList, rp.getRouteId());
                for (ProWorkorderBom bom : routeBomList) {
                    ProRouteProductBom newBom = new ProRouteProductBom();
                    newBom.setRouteId(rp.getRouteId());
                    newBom.setProcessId(bom.getProcessId());
                    newBom.setProductId(skuItemId);
                    newBom.setItemId(bom.getItemId());
                    newBom.setItemCode(bom.getItemCode());
                    newBom.setItemName(bom.getItemName());
                    newBom.setSpecification(bom.getItemSpc());
                    newBom.setUnitOfMeasure(bom.getUnitOfMeasure());
                    newBom.setUnitName(bom.getUnitName());
                    // ★ 用量 = 工单的单位用量（不是总用量）
                    newBom.setQuantity(bom.getQuantity() != null ? bom.getQuantity().doubleValue() : 1.0);
                    newBom.setCreateTime(DateUtils.getNowDate());
                    newBom.setCreateBy(SecurityUtils.getUsername());
                    proRouteProductBomService.insertProRouteProductBom(newBom);
                }
            }
        }

        // 3. 参数回填：将工单 adjustedValue ≠ standardValue 的参数更新到变体路线
        if (paramList != null && !paramList.isEmpty()) {
            for (ProRouteProduct rp : skuRouteProducts) {
                Long skuRouteProductId = rp.getRecordId();

                for (ProWorkorderParam wp : paramList) {
                    String adjusted = (wp.getAdjustedValue() != null) ? wp.getAdjustedValue().trim() : "";
                    // 只回填有实际调整的参数
                    if (adjusted.isEmpty()) continue;

                    // 查找变体路线中对应 templateId 的参数
                    ProRouteProcessParam query = new ProRouteProcessParam();
                    query.setRouteProductId(skuRouteProductId);
                    List<ProRouteProcessParam> existingParams =
                            proRouteProcessParamService.selectProRouteProcessParamByRouteProductId(skuRouteProductId);
                    if (existingParams != null) {
                        for (ProRouteProcessParam pp : existingParams) {
                            if (wp.getTemplateId() != null && wp.getTemplateId().equals(pp.getTemplateId())) {
                                // ★ 用工单调整值覆盖变体路线的标准参数值
                                pp.setParamValue(adjusted);
                                pp.setUpdateTime(DateUtils.getNowDate());
                                pp.setUpdateBy(SecurityUtils.getUsername());
                                proRouteProcessParamService.updateProRouteProcessParam(pp);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 修改生产工单（含BOM和工序参数）
     * 在一个事务中完成：工单头更新 → 旧BOM全量替换 → 工序参数upsert
     *
     * @param workorder 生产工单
     * @param bomList 工单BOM组成列表（全量替换，旧数据会被删除）
     * @param paramList 工单工序参数值列表（按recordId/templateId upsert）
     * @return 修改后的生产工单
     */
    @Override
    @Transactional
    public ProWorkorder updateWorkorderWithBom(ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList)
    {
        Long workorderId = workorder.getWorkorderId();
        if (workorderId == null)
        {
            throw new ServiceException("工单ID不能为空");
        }

        // 1. 更新工单头（含非PREPARE变更追踪）
        updateProWorkorder(workorder);

        // 2. 全量替换BOM：先删后插（自动合并产品BOM + 计算用量方式/损耗/基准单位）
        Map<String, BigDecimal> oldBomQty = snapshotBomQty(workorderId);
        proWorkorderBomService.deleteProWorkorderBomByWorkorderId(workorderId);
        saveWorkorderBomRows(workorder, bomList);
        recordBomChanges(workorderId, oldBomQty, workorder.getBomChangeReason());

        // 3. 工序参数 upsert
        if (paramList != null && !paramList.isEmpty())
        {
            // 查出现有参数，构建 templateId → recordId 映射
            List<ProWorkorderParam> existingParams = proWorkorderParamService.selectProWorkorderParamByWorkorderId(workorderId);
            Map<Long, Long> templateIdToRecordId = new HashMap<>();
            if (existingParams != null)
            {
                for (ProWorkorderParam ep : existingParams)
                {
                    if (ep.getTemplateId() != null)
                    {
                        templateIdToRecordId.put(ep.getTemplateId(), ep.getRecordId());
                    }
                }
            }

            // 收集新参数中的 templateId 集合
            java.util.Set<Long> newTemplateIds = new java.util.HashSet<>();
            for (ProWorkorderParam param : paramList)
            {
                if (param.getTemplateId() != null)
                {
                    newTemplateIds.add(param.getTemplateId());
                }
            }

            // 删除不在新列表中的旧参数
            if (existingParams != null)
            {
                java.util.List<Long> toDelete = new ArrayList<>();
                for (ProWorkorderParam ep : existingParams)
                {
                    if (ep.getTemplateId() != null && !newTemplateIds.contains(ep.getTemplateId()))
                    {
                        toDelete.add(ep.getRecordId());
                    }
                }
                if (!toDelete.isEmpty())
                {
                    proWorkorderParamService.deleteProWorkorderParamByRecordIds(toDelete.toArray(new Long[0]));
                }
            }

            // upsert 每个参数
            for (ProWorkorderParam param : paramList)
            {
                param.setWorkorderId(workorderId);
                if (param.getFactoryId() == null)
                    param.setFactoryId(workorder.getFactoryId());

                // 确定是否已有 recordId（前端传入 或 按 templateId 匹配已有记录）
                Long existingRecordId = param.getRecordId();
                if (existingRecordId == null && param.getTemplateId() != null)
                {
                    existingRecordId = templateIdToRecordId.get(param.getTemplateId());
                }

                if (existingRecordId != null)
                {
                    param.setRecordId(existingRecordId);
                    proWorkorderParamService.updateProWorkorderParam(param);
                }
                else
                {
                    proWorkorderParamService.insertProWorkorderParam(param);
                }
            }
        }
        else
        {
            // paramList 为空时，删除所有旧参数
            proWorkorderParamService.deleteProWorkorderParamByWorkorderId(workorderId);
        }

        // 4. 重新查询返回最新数据
        return selectProWorkorderByWorkorderId(workorderId);
    }

    /**
     * 偏离检测：比较提交的 BOM/参数 与 路线标准（后端唯一权威判定）
     * 纯计算，不持久化。前端据此弹窗询问用户是否创建变体。
     */
    @Override
    public ProWorkorderDeviationVO checkDeviation(
            ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList) {
        ProWorkorderDeviationVO result = new ProWorkorderDeviationVO();
        List<ProWorkorderDeviationVO.DeviationItem> items = new ArrayList<>();

        Long routeProductId = workorder.getRouteProductId();
        if (routeProductId == null) {
            result.setHasDeviation(false);
            result.setDeviations(items);
            return result;
        }

        ProRouteProduct routeProduct = proRouteProductService.selectProRouteProductByRecordId(routeProductId);
        if (routeProduct == null) {
            result.setHasDeviation(false);
            result.setDeviations(items);
            return result;
        }

        // —— BOM 偏离检测：vs route_product_bom ——
        List<ProRouteProductBom> routeBoms = proRouteProductBomService
                .selectProRouteProductBomByRouteId(routeProduct.getRouteId());

        // 过滤出当前产品的 BOM 行（同一路线可能关联多个产品）
        List<ProRouteProductBom> filteredBoms = new ArrayList<>();
        Map<Long, ProRouteProductBom> routeBomMap = new HashMap<>();
        if (routeBoms != null) {
            routeBoms.stream()
                .filter(b -> b.getProductId() == null
                    || b.getProductId().equals(routeProduct.getItemId()))
                .forEach(b -> {
                    filteredBoms.add(b);
                    // putIfAbsent：同一物料多工序时保留首条，避免覆盖
                    routeBomMap.putIfAbsent(b.getItemId(), b);
                });
        }

        Map<Long, ProWorkorderBom> currBomMap = new HashMap<>();
        if (bomList != null) {
            bomList.stream()
                .filter(b -> b.getItemId() != null)
                .forEach(b -> currBomMap.putIfAbsent(b.getItemId(), b));
        }

        // 检查变更/新增
        if (bomList != null) {
            for (ProWorkorderBom b : bomList) {
                if (b.getItemId() == null) continue;
                ProRouteProductBom o = routeBomMap.get(b.getItemId());
                if (o == null) {
                    items.add(buildDeviation("BOM", b.getItemCode(), b.getItemName(),
                            b.getUnitName(), "-", str(b.getQuantity()), "物料新增"));
                } else {
                    double std = o.getQuantity() != null ? o.getQuantity() : 0;
                    double cur = b.getQuantity() != null ? b.getQuantity().doubleValue() : 0;
                    if (Math.abs(cur - std) > 0.0001) {
                        items.add(buildDeviation("BOM", b.getItemCode(), b.getItemName(),
                                b.getUnitName(), String.valueOf(std), String.valueOf(cur), "用量变更"));
                    }
                }
            }
        }
        // 检查删除（仅检查已过滤出的当前产品BOM行）
        for (ProRouteProductBom o : filteredBoms) {
            if (o.getItemId() != null && !currBomMap.containsKey(o.getItemId())) {
                items.add(buildDeviation("BOM", o.getItemCode(), o.getItemName(),
                        o.getUnitName(), String.valueOf(o.getQuantity()), "-", "物料已删"));
            }
        }

        // —— 参数偏离检测：vs route_process_param ——
        List<ProRouteProcessParam> routeParams = proRouteProcessParamService
                .selectProRouteProcessParamByRouteProductId(routeProductId);
        Map<Long, String> routeParamMap = new HashMap<>();
        if (routeParams != null) {
            routeParams.forEach(p -> {
                if (p.getTemplateId() != null) {
                    routeParamMap.put(p.getTemplateId(), p.getParamValue() != null ? p.getParamValue() : "");
                }
            });
        }

        if (paramList != null) {
            // 先找出所有发生调整的参数模板ID，一次性批量加载模板及其工序，消除逐参数 N+1
            List<Long> adjustedTemplateIds = new ArrayList<>();
            for (ProWorkorderParam p : paramList) {
                if (p.getTemplateId() == null) continue;
                String adj = (p.getAdjustedValue() != null) ? p.getAdjustedValue().trim() : "";
                if (adj.isEmpty()) continue;
                String std = routeParamMap.getOrDefault(p.getTemplateId(),
                        p.getStandardValue() != null ? p.getStandardValue() : "");
                if (!adj.equals(std)) adjustedTemplateIds.add(p.getTemplateId());
            }
            Map<Long, ProParamTemplate> tmplById = loadTemplatesByIds(adjustedTemplateIds);
            Set<Long> processIds = new HashSet<>();
            for (ProParamTemplate t : tmplById.values()) {
                if (t.getProcessId() != null) processIds.add(t.getProcessId());
            }
            Map<Long, ProProcess> procById = loadProcessesByIds(processIds);

            for (ProWorkorderParam p : paramList) {
                if (p.getTemplateId() == null) continue;
                String adj = (p.getAdjustedValue() != null) ? p.getAdjustedValue().trim() : "";
                if (adj.isEmpty()) continue;
                String std = routeParamMap.getOrDefault(p.getTemplateId(),
                        p.getStandardValue() != null ? p.getStandardValue() : "");
                if (!adj.equals(std)) {
                    ProParamTemplate tmpl = tmplById.get(p.getTemplateId());
                    String paramName = "";
                    String processName = "";
                    if (tmpl != null) {
                        paramName = tmpl.getParamName() != null ? tmpl.getParamName() : "";
                        ProProcess proc = tmpl.getProcessId() != null ? procById.get(tmpl.getProcessId()) : null;
                        if (proc != null) processName = proc.getProcessName() != null ? proc.getProcessName() : "";
                    }
                    items.add(buildDeviation("参数", paramName, processName,
                            "", std, adj, "参数调整"));
                }
            }
        }

        result.setHasDeviation(!items.isEmpty());
        result.setDeviations(items);
        return result;
    }

    private ProWorkorderDeviationVO.DeviationItem buildDeviation(
            String source, String itemCode, String itemName,
            String unitName, String standardVal, String actualVal, String diffLabel) {
        ProWorkorderDeviationVO.DeviationItem d = new ProWorkorderDeviationVO.DeviationItem();
        d.setSource(source);
        d.setItemCode(itemCode != null ? itemCode : "");
        d.setItemName(itemName != null ? itemName : "");
        d.setUnitName(unitName != null ? unitName : "");
        d.setStandardVal(standardVal != null ? standardVal : "");
        d.setActualVal(actualVal != null ? actualVal : "");
        d.setDiffLabel(diffLabel);
        return d;
    }

    private String str(Object o) { return o != null ? String.valueOf(o) : ""; }
}
