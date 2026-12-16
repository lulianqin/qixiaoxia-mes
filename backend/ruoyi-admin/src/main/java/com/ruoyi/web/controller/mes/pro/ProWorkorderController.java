package com.ruoyi.web.controller.mes.pro;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.web.controller.mes.pro.export.ProFlowSheetExporter;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.ProTask;
import com.ruoyi.system.domain.mes.pur.PurOrder;
import com.ruoyi.system.service.mes.pur.IPurOrderService;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;
import com.ruoyi.system.domain.mes.md.MdProductBom;
import com.ruoyi.system.service.mes.md.IMdItemService;
import com.ruoyi.system.service.mes.md.IMdItemTypeAttrService;
import com.ruoyi.system.service.mes.md.IMdProductBomService;
import com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator;
import com.ruoyi.system.domain.mes.pro.ProWorkorderCreateRequest;
import com.ruoyi.system.domain.mes.pro.ProWorkorderDetailVO;
import com.ruoyi.system.domain.mes.pro.ProWorkorderDeviationVO;
import com.ruoyi.system.service.mes.pro.IProWorkorderService;
import com.ruoyi.system.service.mes.pro.IProTaskService;
import com.ruoyi.system.domain.mes.ai.AiAttrExtractRequest;
import com.ruoyi.system.service.mes.ai.impl.AiAttrExtractService;
import com.ruoyi.system.service.mes.pro.IScheduleService;
import com.ruoyi.system.service.mes.pro.IProFeedbackService;
import com.ruoyi.system.service.mes.pro.IProWorkorderDocService;
import com.ruoyi.system.service.mes.pro.TaskReportDefaultsApplier;
import com.ruoyi.system.domain.mes.pro.ProDocGenerationRequestVO;
import com.ruoyi.system.domain.mes.pro.ProDocGenerationResultVO;
import com.ruoyi.system.domain.mes.pro.ProWorkorderKitDashboardVO;
import com.ruoyi.system.domain.mes.pro.ProOutsourceWorkorderInfoVO;
import com.ruoyi.system.domain.mes.pro.ProConstants;
import com.ruoyi.system.domain.mes.pro.ProRouteProcess;
import com.ruoyi.system.domain.mes.pro.ProRouteAttr;
import com.ruoyi.system.domain.mes.pro.ProRouteProduct;
import com.ruoyi.system.mapper.mes.pro.ProRouteProcessMapper;
import com.ruoyi.system.mapper.mes.pro.ProRouteProductMapper;
import com.ruoyi.system.service.mes.pro.IProRouteAttrService;
import com.ruoyi.system.domain.mes.wm.WmOutsourceOrder;
import com.ruoyi.system.domain.mes.wm.WmIssueHeader;
import com.ruoyi.system.domain.mes.wm.WmItemRecpt;
import com.ruoyi.system.domain.mes.wm.WmProductRecpt;
import com.ruoyi.system.domain.mes.qc.QcIpqc;
import com.ruoyi.system.service.mes.wm.IOutsourceService;
import com.ruoyi.system.service.mes.wm.IWmIssueHeaderService;
import com.ruoyi.system.service.mes.wm.IWmItemRecptService;
import com.ruoyi.system.service.mes.wm.IWmProductRecptService;
import com.ruoyi.system.service.mes.qc.IQcIpqcService;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.common.core.page.TableDataInfo;

/**
 * 生产工单Controller
 *
 * @author qixiaoxia
 * @date 2026-06-18
 */
@RestController
@RequestMapping("/mes/pro/workorder")
public class ProWorkorderController extends BaseController
{
    private static final Logger log = LoggerFactory.getLogger(ProWorkorderController.class);

    @Autowired
    private IProWorkorderService proWorkorderService;

    @Autowired
    private com.ruoyi.system.service.mes.pro.IProWorkorderFullService proWorkorderFullService;

    @Autowired
    private IMdItemService mdItemService;

    @Autowired
    private IMdItemTypeAttrService mdItemTypeAttrService;

    @Autowired
    private IProRouteAttrService proRouteAttrService;

    @Autowired
    private ProRouteProductMapper proRouteProductMapper;

    @Autowired
    private IMdProductBomService mdProductBomService;

    @Autowired
    private AutoCodeGenerator autoCodeGenerator;

    @Autowired
    private IPurOrderService purOrderService;

    @Autowired
    private com.ruoyi.system.service.mes.wm.IWmStockReservationService stockReservationService;

    @Autowired
    private IScheduleService scheduleService;
    @Autowired
    private IProWorkorderDocService proWorkorderDocService;
    @Autowired
    private IProTaskService proTaskService;

    @Autowired
    private IProFeedbackService proFeedbackService;

    @Autowired
    private TaskReportDefaultsApplier defaultsApplier;

    @Autowired
    private ProRouteProcessMapper proRouteProcessMapper;

    @Autowired
    private IOutsourceService outsourceService;

    @Autowired
    private IWmIssueHeaderService issueHeaderService;

    @Autowired
    private IWmItemRecptService itemRecptService;

    @Autowired
    private IWmProductRecptService productRecptService;

    @Autowired
    private IQcIpqcService ipqcService;

    @Autowired
    private AiAttrExtractService aiAttrExtractService;

    /**
     * 查询生产工单列表
     *
     * @param includeProgress 为 true 时回填在制进度字段（完成率、当前工序、预计完工等），
     *                        仅工单列表页使用，避免影响其他复用 /list 的下拉/看板。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProWorkorder proWorkorder,
            @RequestParam(required = false, defaultValue = "false") boolean includeProgress)
    {
        applySelfDataScope(proWorkorder);
        startPage();
        List<ProWorkorder> list = proWorkorderService.selectProWorkorderList(proWorkorder);
        if (includeProgress)
        {
            proWorkorderService.enrichProgress(list);
        }
        return getDataTable(list);
    }

    /**
     * 工单列表“仅本人数据权限”：无“全部数据”角色、且有“仅本人(5)”角色时，
     * 只返回本人创建或负责人为本人的工单。仅作用于 /list。
     */
    private void applySelfDataScope(ProWorkorder query)
    {
        if (query == null || SecurityUtils.isAdmin())
        {
            return;
        }
        com.ruoyi.common.core.domain.entity.SysUser user = SecurityUtils.getLoginUser().getUser();
        List<SysRole> roles = user.getRoles();
        if (roles == null || roles.isEmpty())
        {
            return;
        }
        boolean selfScope = false;
        for (SysRole role : roles)
        {
            if (!UserConstants.ROLE_NORMAL.equals(role.getStatus()))
            {
                continue;
            }
            if (Constants.Dept.DATA_SCOPE_ALL.equals(role.getDataScope()))
            {
                return;
            }
            if (Constants.Dept.DATA_SCOPE_SELF.equals(role.getDataScope()))
            {
                selfScope = true;
            }
        }
        if (selfScope)
        {
            query.setSelfUserId(user.getUserId());
            query.setSelfUsername(user.getUserName());
        }
    }

    /**
     * 查询所有生产工单列表
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/listAll")
    public AjaxResult listAll()
    {
        List<ProWorkorder> list = proWorkorderService.selectAll();
        return success(list);
    }

    /**
     * 导出生产工单列表
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:export')")
    @Log(title = "生产工单", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ProWorkorder proWorkorder)
    {
        List<ProWorkorder> list = proWorkorderService.selectProWorkorderList(proWorkorder);
        ExcelUtil<ProWorkorder> util = new ExcelUtil<ProWorkorder>(ProWorkorder.class);
        util.exportExcel(response, list, "生产工单数据");
    }

    /**
     * 生成生产流转单：自动带出订单/工单字段并生成 -sN 生产编号，人工补全字段覆盖
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:flowSheet')")
    @Log(title = "生产流转单", businessType = BusinessType.UPDATE)
    @PostMapping("/flowSheet/generate")
    public AjaxResult generateFlowSheet(@RequestBody ProWorkorder req)
    {
        return success(proWorkorderService.generateFlowSheet(req.getWorkorderId(), req));
    }

    /**
     * 导出生产流转单（Excel 套打）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:flowSheet')")
    @Log(title = "生产流转单导出", businessType = BusinessType.EXPORT)
    @PostMapping("/flowSheet/export/{workorderId}")
    public void exportFlowSheet(HttpServletResponse response, @PathVariable("workorderId") Long workorderId,
                                @RequestBody(required = false) Map<String, String> body)
            throws Exception
    {
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderId(workorderId);
        if (wo == null)
        {
            response.sendError(404, "工单不存在");
            return;
        }
        String qrDataUrl = body == null ? null : body.get("qrDataUrl");
        wo = proWorkorderService.enrichFlowSheet(wo);
        ProFlowSheetExporter.export(response, wo, buildFlowSheetAttrs(wo), qrDataUrl);
    }

    /**
     * 生产流转单预览数据：工单通用字段 + 分类驱动的生产属性（只读，不产生二次录入表单）。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:flowSheet')")
    @GetMapping("/flowSheet/{workorderId}")
    public AjaxResult flowSheet(@PathVariable("workorderId") Long workorderId)
    {
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) return error("工单不存在");
        wo = proWorkorderService.enrichFlowSheet(wo);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("workorder", wo);
        data.put("productAttrs", buildFlowSheetAttrRows(wo, "PRODUCT", true));
        data.put("productionAttrs", buildFlowSheetAttrRows(wo, "PRODUCTION", true));
        return success(data);
    }

    /**
     * 生产流转单保存：复用流转单生成/补全逻辑，仅持久化流转单可编辑字段。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:flowSheetSave')")
    @Log(title = "生产流转单保存", businessType = BusinessType.UPDATE)
    @PutMapping("/flowSheet/save/{workorderId}")
    public AjaxResult saveFlowSheet(@PathVariable("workorderId") Long workorderId,
                                    @RequestBody ProWorkorder patch)
    {
        return success(proWorkorderService.generateFlowSheet(workorderId, patch));
    }

    /**
     * 流转单属性：产品属性按工单产品分类取，生产属性按工单工艺路线取（未配置时回退产品分类）。
     * 同时把产品主图回填为流转单产品图片的兜底值。
     *
     * @param includeEmpty 为 true 时输出值为空的属性行（流转单编辑页需要展示全部可填属性）
     */
    private List<Map<String, Object>> buildFlowSheetAttrRows(ProWorkorder wo, String scope, boolean includeEmpty)
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        MdItem item = wo.getProductId() == null ? null : mdItemService.selectMdItemById(wo.getProductId());
        if (item != null && StringUtils.isEmpty(wo.getProductImage()))
        {
            wo.setProductImage(item.getImageUrl());
        }
        Map<String, Object> values = wo.getLineAttrs();
        if (values == null || values.isEmpty()) values = new LinkedHashMap<>();
        // 生产属性按工艺路线配置渲染
        if ("PRODUCTION".equals(scope))
        {
            return buildProductionAttrRows(wo, values, includeEmpty);
        }
        if (item == null || item.getItemTypeId() == null)
        {
            return rows;
        }
        List<MdItemTypeAttr> schema = mdItemTypeAttrService.selectEffAttrSchema(
                SecurityUtils.getFactoryId(), item.getItemTypeId());
        for (MdItemTypeAttr attr : schema)
        {
            String attrScope = attr.getAttrScope() == null ? "PRODUCT" : attr.getAttrScope();
            if (!scope.equals(attrScope)) continue;
            addAttrRow(rows, attr.getAttrCode(), attr.getAttrName(), attr.getAttrUnit(),
                    attr.getWidgetType(), values.get(attr.getAttrCode()), includeEmpty);
        }
        return rows;
    }

    /** 生产属性行：路线已配置按路线，未配置由 Service 回退产品分类；都取不到时降级展示已存键值 */
    private List<Map<String, Object>> buildProductionAttrRows(ProWorkorder wo, Map<String, Object> values,
            boolean includeEmpty)
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        List<ProRouteAttr> schema = proRouteAttrService.selectProdAttrSchema(
                resolveWorkorderRouteId(wo), wo.getProductId());
        if (schema == null || schema.isEmpty())
        {
            values.forEach((k, v) -> addAttrRow(rows, k, k, null, "TEXT", v, includeEmpty));
            return rows;
        }
        for (ProRouteAttr attr : schema)
        {
            addAttrRow(rows, attr.getAttrCode(), attr.getAttrName(), attr.getAttrUnit(),
                    attr.getWidgetType(), values.get(attr.getAttrCode()), includeEmpty);
        }
        return rows;
    }

    /** 工单绑定的路线产品记录 → 工艺路线ID；无绑定或记录不存在返回 null */
    private Long resolveWorkorderRouteId(ProWorkorder wo)
    {
        if (wo.getRouteProductId() == null) return null;
        ProRouteProduct binding = proRouteProductMapper.selectProRouteProductByRecordId(wo.getRouteProductId());
        return binding == null ? null : binding.getRouteId();
    }

    private void addAttrRow(List<Map<String, Object>> rows, String code, String name, String unit,
                            String widgetType, Object value, boolean includeEmpty)
    {
        String text = attrText(value);
        if (text.isEmpty() && !includeEmpty) return;
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("attrCode", code);
        row.put("attrName", name);
        row.put("attrUnit", unit);
        row.put("widgetType", widgetType == null ? "TEXT" : widgetType);
        row.put("attrValue", text);
        row.put("label", name + (StringUtils.isNotEmpty(unit) ? "(" + unit + ")" : ""));
        rows.add(row);
    }

    private String attrText(Object value)
    {
        if (value == null) return "";
        if (value instanceof java.util.Collection<?> collection)
        {
            return collection.stream().map(String::valueOf).collect(Collectors.joining("、"));
        }
        return String.valueOf(value);
    }

    private Map<String, String> buildFlowSheetAttrs(ProWorkorder wo)
    {
        Map<String, String> result = new LinkedHashMap<>();
        for (String scope : new String[] { "PRODUCT", "PRODUCTION" })
        {
            for (Map<String, Object> row : buildFlowSheetAttrRows(wo, scope, false))
            {
                result.put(String.valueOf(row.get("label")), String.valueOf(row.get("attrValue")));
            }
        }
        return result;
    }

    /**
     * 获取生产工单详细信息
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping(value = "/{workorderId}")
    public AjaxResult getInfo(@PathVariable("workorderId") Long workorderId)
    {
        return success(proWorkorderService.selectProWorkorderByWorkorderId(workorderId));
    }

    /**
     * 获取生产工单详情（含BOM和工序参数，合并返回）
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping(value = "/detail/{workorderId}")
    public AjaxResult getDetail(@PathVariable("workorderId") Long workorderId)
    {
        ProWorkorderDetailVO vo = proWorkorderService.getWorkorderDetail(workorderId);
        return success(vo);
    }

    /**
     * 新增生产工单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:add')")
    @Log(title = "生产工单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody ProWorkorder proWorkorder)
    {
        proWorkorderService.checkWorkorderCodeUnique(proWorkorder);
        proWorkorderService.insertProWorkorder(proWorkorder);
        return success(proWorkorder);
    }

    /**
     * 新增生产工单（含BOM和工序参数）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:add')")
    @Log(title = "生产工单(含BOM)", businessType = BusinessType.INSERT)
    @PostMapping("/createWithBom")
    public AjaxResult createWithBom(@RequestBody ProWorkorderCreateRequest request)
    {
        ProWorkorder workorder = proWorkorderService.createWorkorderWithBom(
            request.getWorkorder(), request.getBomList(), request.getParamList());
        // 自动排产：工单创建后自动生成工序任务
        try { scheduleService.scheduleWorkOrder(workorder.getWorkorderId()); } catch (Exception e) { log.warn("自动排产失败: workorderId={}, error={}", workorder.getWorkorderId(), e.toString()); }
        return success(workorder);
    }

    /**
     * 开单页内置：生成工单编码（固定 WORKORDER_NO 规则，不暴露编码规则管理权限）
     */
    @PostMapping("/nextCode")
    public AjaxResult nextCode()
    {
        try
        {
            return AjaxResult.success("编码生成成功", autoCodeGenerator.genSerialCode("WORKORDER_NO", null));
        }
        catch (Exception e)
        {
            return AjaxResult.error("编码生成失败：" + e.getMessage());
        }
    }

    /**
     * 开单页内置：AI 从印刷/包装/发货/备注原文抽取生产属性（纯计算，不落库）。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:add,mes:pro:workorder:edit,mes:sal:order:workorder')")
    @PostMapping("/extractAttrs")
    public AjaxResult extractAttrs(@RequestBody AiAttrExtractRequest request)
    {
        return success(aiAttrExtractService.extract(request));
    }

    /**
     * 开单页内置：按产品查询产品级 BOM（页面预填物料明细用，无需 BOM 管理权限）
     */
    @GetMapping("/bomList")
    public TableDataInfo bomList(MdProductBom mdProductBom)
    {
        startPage();
        return getDataTable(mdProductBomService.selectMdProductBomList(mdProductBom));
    }

    /**
     * 新增生产工单（独立开单页）：主工单 + BOM + 参数 + 工序调整 + 采购单/加工单草稿，一次事务提交。
     * 销售订单「生成工单」入口持 mes:sal:order:workorder，列表手工新增持 mes:pro:workorder:add。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:add,mes:sal:order:workorder')")
    @Log(title = "生产工单(开单页)", businessType = BusinessType.INSERT)
    @PostMapping("/createFull")
    public AjaxResult createFull(
            @RequestBody com.ruoyi.system.domain.mes.pro.WorkorderFullSubmitVO request)
    {
        ProWorkorder workorder = proWorkorderFullService.createFull(request);
        try { scheduleService.scheduleWorkOrder(workorder.getWorkorderId()); }
        catch (Exception e) { log.warn("自动排产失败: workorderId={}, error={}", workorder.getWorkorderId(), e.toString()); }
        return success(workorder);
    }

    /**
     * 修改生产工单（独立开单页）：重建工序快照与草稿单据。
     * 销售订单开单链路持 mes:sal:order:workorder 的用户可继续修正自己生成的工单。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:edit,mes:sal:order:workorder')")
    @Log(title = "生产工单(开单页)", businessType = BusinessType.UPDATE)
    @PutMapping("/updateFull/{workorderId}")
    public AjaxResult updateFull(@PathVariable Long workorderId,
            @RequestBody com.ruoyi.system.domain.mes.pro.WorkorderFullSubmitVO request)
    {
        ProWorkorder workorder = proWorkorderFullService.updateFull(workorderId, request);
        try { scheduleService.scheduleWorkOrder(workorder.getWorkorderId()); }
        catch (Exception e) { log.warn("自动排产失败: workorderId={}", e.getMessage()); }
        return success(workorder);
    }

    /**
     * 工单看板：单独新增一张采购单草稿（与开单页单据配置同一表单与结构）
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:edit,mes:pur:order:add')")
    @Log(title = "工单看板新增采购单", businessType = BusinessType.INSERT)
    @PostMapping("/{workorderId}/purchaseDoc")
    public AjaxResult addPurchaseDoc(@PathVariable Long workorderId,
            @RequestBody com.ruoyi.system.domain.mes.pro.WorkorderPurDocVO doc)
    {
        return success(proWorkorderFullService.createPurchaseDoc(workorderId, doc));
    }

    /**
     * 工单看板：单独新增一张加工单草稿（与开单页单据配置同一表单与结构）
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:edit,mes:wm:outsource:add')")
    @Log(title = "工单看板新增加工单", businessType = BusinessType.INSERT)
    @PostMapping("/{workorderId}/processDoc")
    public AjaxResult addProcessDoc(@PathVariable Long workorderId,
            @RequestBody com.ruoyi.system.domain.mes.pro.WorkorderProcDocVO doc)
    {
        return success(proWorkorderFullService.createProcessDoc(workorderId, doc));
    }

    /**
     * 开单页回显：主工单 + BOM + 参数 + 工序 + 已生成采购单/加工单。
     * 编辑/新增入口（edit、add、生成工单）均需能回显，避免仅持入口权限时 403。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:query,mes:pro:workorder:edit,mes:sal:order:workorder')")
    @GetMapping("/fullDetail/{workorderId}")
    public AjaxResult fullDetail(@PathVariable Long workorderId)
    {
        return success(proWorkorderFullService.getFullDetail(workorderId));
    }

    /**
     * 复制工单模板：清空单号/状态/执行数据，前端微调后走 createFull 保存为新工单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:add')")
    @GetMapping("/copyTemplate/{workorderId}")
    public AjaxResult copyTemplate(@PathVariable Long workorderId)
    {
        return success(proWorkorderFullService.getCopyTemplate(workorderId));
    }

    /**
     * 偏离检测：比较提交的 BOM/参数 与 路线标准。
     * 纯计算，不持久化。前端据此弹窗询问用户是否创建变体。
     * 新增/编辑向导共用此接口，add 或 edit 权限任一即可（手工新增入口回收后，
     * 仅有 edit 权限的角色编辑工单时偏离检测不能 403）。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:workorder:add,mes:pro:workorder:edit')")
    @PostMapping("/checkDeviation")
    public AjaxResult checkDeviation(@RequestBody ProWorkorderCreateRequest request)
    {
        ProWorkorderDeviationVO result = proWorkorderService.checkDeviation(
            request.getWorkorder(), request.getBomList(), request.getParamList());
        return success(result);
    }

    /**
     * 修改生产工单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生产工单", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProWorkorder proWorkorder)
    {
        return toAjax(proWorkorderService.updateProWorkorder(proWorkorder));
    }

    /**
     * 修改生产工单（含BOM和工序参数）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生产工单(含BOM)", businessType = BusinessType.UPDATE)
    @PutMapping("/updateWithBom")
    public AjaxResult updateWithBom(@RequestBody ProWorkorderCreateRequest request)
    {
        ProWorkorder workorder = proWorkorderService.updateWorkorderWithBom(
            request.getWorkorder(), request.getBomList(), request.getParamList());
        // 自动排产：工单修改后重新生成工序任务
        try { scheduleService.scheduleWorkOrder(workorder.getWorkorderId()); } catch (Exception e) { log.warn("自动排产失败: workorderId={}", e.getMessage()); }
        return success(workorder);
    }

    /**
     * 删除生产工单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:remove')")
    @Log(title = "生产工单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{workorderIds}")
    public AjaxResult remove(@PathVariable Long[] workorderIds)
    {
        return toAjax(proWorkorderService.deleteProWorkorderByWorkorderIds(workorderIds));
    }

    /**
     * 开工前检查 + 自动生成领料单 + 开工
     * 四步：物料齐套检查 → 排产检查 → 按工序生成领料单 → 开工
     * 排产检查FAIL时，有 mes:pro:workorder:override 权限可传 force=true 豁免开工（需填 reason）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit') and (!#force or @ss.hasPermi('mes:pro:workorder:override'))")
    @Log(title = "生产工单开工检查", businessType = BusinessType.UPDATE)
    @PutMapping("/startWithCheck/{workorderId}")
    public AjaxResult startWithCheck(@PathVariable Long workorderId,
                                     @RequestParam(defaultValue = "false") boolean force,
                                     @RequestParam(required = false) String reason)
    {
        List<java.util.Map<String, Object>> steps = proWorkorderService.preStartCheck(workorderId, force, reason);
        return success(steps);
    }

    /**
     * 物料齐套检查（实时计算，不持久化）
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/checkMaterial/{workorderId}")
    public AjaxResult checkMaterial(@PathVariable Long workorderId)
    {
        return success(proWorkorderService.checkMaterialReadiness(workorderId));
    }

    /**
     * 取消工单：PREPARE/PRODUCING → CANCEL，级联关闭加工单、取消采购单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生产工单取消", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{workorderId}")
    public AjaxResult cancel(@PathVariable Long workorderId,
            @RequestParam(value = "reason", required = false) String reason)
    {
        if (reason == null || reason.trim().isEmpty())
        {
            return AjaxResult.error("请填写取消原因");
        }
        return toAjax(proWorkorderService.cancelWorkorder(workorderId, reason));
    }

    /**
     * 加载工单齐套看板 — 汇总物料分析及领料/采购/退料/入库四类单据状态
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/kitDashboard/{workorderId}")
    public AjaxResult kitDashboard(@PathVariable Long workorderId)
    {
        ProWorkorderKitDashboardVO vo = proWorkorderDocService.loadKitDashboard(workorderId);
        return success(vo);
    }

    /**
     * 一键批量生成单据（齐套看板内操作）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "工单齐套文档生成", businessType = BusinessType.INSERT)
    @PostMapping("/generateDocs")
    public AjaxResult generateDocs(@RequestBody ProDocGenerationRequestVO request)
    {
        ProDocGenerationResultVO result = proWorkorderDocService.generateDocuments(request);
        return success(result);
    }

    /**
     * 单独生成产品入库单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生成产品入库单", businessType = BusinessType.INSERT)
    @PostMapping("/generateReceipt/{workorderId}")
    public AjaxResult generateReceipt(@PathVariable Long workorderId)
    {
        return success(proWorkorderDocService.generateProductReceipt(workorderId));
    }

    /**
     * 单独生成退料单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生成退料单", businessType = BusinessType.INSERT)
    @PostMapping("/generateReturn/{workorderId}")
    public AjaxResult generateReturn(@PathVariable Long workorderId)
    {
        return success(proWorkorderDocService.generateMaterialReturn(workorderId));
    }

    /**
     * 单独生成采购单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "生成采购单", businessType = BusinessType.INSERT)
    @PostMapping("/generatePurOrder/{workorderId}")
    public AjaxResult generatePurOrder(@PathVariable Long workorderId)
    {
        java.util.Map<String, Object> result = proWorkorderDocService.generatePurchaseOrder(workorderId);
        return success(result);
    }

    /**
     * 采购单快捷创建向导 — 返回推荐数据（供应商、数量），不写库
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/purOrderWizard/{workorderId}")
    public AjaxResult purOrderWizard(@PathVariable Long workorderId)
    {
        return success(proWorkorderDocService.buildPurOrderWizard(workorderId));
    }

    /**
     * 采购向导弹窗确认提交 — 接收主表信息与用户勾选/修改后的物料行，按统一供应商生成一张采购单
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:edit')")
    @Log(title = "采购向导生成采购单", businessType = BusinessType.INSERT)
    @PostMapping("/purOrderWizard/{workorderId}/submit")
    public AjaxResult submitPurOrderWizard(@PathVariable Long workorderId,
            @RequestBody com.ruoyi.system.domain.mes.pro.PurOrderWizardSubmitVO body)
    {
        return success(proWorkorderDocService.submitPurOrderWizard(workorderId, body));
    }

    /**
     * 移动端报工入口：按工单编码一次查询工单 + 可报工任务列表（PRODUCING 状态）。
     * 替代移动端原先的两次请求（先查工单列表再查任务列表）。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/feedbackEntry/{workorderCode}")
    public AjaxResult feedbackEntry(@PathVariable String workorderCode)
    {
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderCode(workorderCode);
        if (wo == null) {
            return error("未找到工单：" + workorderCode);
        }
        if (!"PREPARE".equals(wo.getStatus()) && !"PRODUCING".equals(wo.getStatus())) {
            return error("该工单状态为「" + wo.getStatus() + "」，仅待生产/生产中可报工");
        }
        // 查该工单的任务：外协任务(workstation_code=VENDOR 或 路线工序标记外协)打标，前端分流引导
        ProTask taskQuery = new ProTask();
        taskQuery.setWorkorderId(wo.getWorkorderId());
        List<ProTask> allTasks = proTaskService.selectProTaskList(taskQuery);
        // 全部任务按工艺路线顺序（order_num）排序并标记外协
        List<ProTask> sortedTasks = sortAndMarkTasks(allTasks, allTasks);
        // 可报工任务：PRODUCING 状态全部展示（含外协工序，前端打"外协"标签并引导转外协发货）
        List<ProTask> reportableTasks = sortedTasks.stream()
                .filter(t -> "PRODUCING".equals(t.getStatus()))
                .collect(Collectors.toList());
        // 外协任务：展示在"外协"区域（派工工作站=VENDOR 或 路线工序标记外协）
        List<ProTask> outsourceTasks = sortedTasks.stream()
                .filter(t -> "1".equals(t.getIsOutsource()))
                .collect(Collectors.toList());
        fillPendingFeedbackCount(allTasks);
        // 工单维度报工入口：富化上机数量默认值与质检锁态
        defaultsApplier.apply(reportableTasks);

        Map<String, Object> result = new HashMap<>();
        result.put("workorder", wo);
        result.put("tasks", reportableTasks);
        result.put("outsourceTasks", outsourceTasks);
        return success(result);
    }

    /**
     * 移动端首页工单列表：按工单状态分页查询（待生产/生产中/已完成/全部），
     * 并回填逾期天数（需求日期早于今天且工单未完成）。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/mobileList")
    public TableDataInfo mobileList(@RequestParam(required = false) String status)
    {
        startPage();
        ProWorkorder query = new ProWorkorder();
        if (StringUtils.isNotEmpty(status))
        {
            query.setStatus(status);
        }
        List<ProWorkorder> list = proWorkorderService.selectProWorkorderList(query);
        fillOverdueDays(list);
        proWorkorderService.enrichProgress(list);
        enrichMobileActions(list);
        return getDataTable(list);
    }

    /** 移动端首页顶部汇总：工单数量 + 待办任务数量（当前筛选状态内） */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/mobileSummary")
    public AjaxResult mobileSummary(@RequestParam(required = false) String status)
    {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("workorderCount", proWorkorderService.countMobileWorkorders(status));
        data.put("pendingTaskCount", proWorkorderService.countMobilePendingTasks(status));
        return success(data);
    }

    /**
     * 移动端首页卡片补充：当前工序、剩余待处理工序数、当前工序可操作按钮。
     * 按钮只返回权限标识，前端按当前登录人权限决定是否展示。
     */
    private void enrichMobileActions(List<ProWorkorder> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }
        Long userId = SecurityUtils.getUserId();
        boolean admin = SecurityUtils.isAdmin();
        for (ProWorkorder wo : list)
        {
            // 已完工/已取消/已关闭的工单不再提供操作（避免展示点不动的报工/开工）
            if (ProConstants.WORKORDER_STATUS_COMPLETED.equals(wo.getStatus())
                    || ProConstants.WORKORDER_STATUS_CANCEL.equals(wo.getStatus())
                    || "CLOSED".equals(wo.getStatus()))
            {
                wo.setPendingTaskCount(0);
                wo.setActionKey(null);
                wo.setActionLabel(null);
                wo.setActionPerm(null);
                wo.setActionOutsourceOrderId(null);
                wo.setCurrentTaskId(null);
                continue;
            }
            ProTask q = new ProTask();
            q.setWorkorderId(wo.getWorkorderId());
            List<ProTask> tasks = proTaskService.selectProTaskList(q);
            List<ProTask> sorted = sortAndMarkTasks(tasks, tasks);
            List<ProTask> remaining = sorted.stream()
                    .filter(t -> !ProConstants.TASK_STATUS_COMPLETED.equals(t.getStatus())
                            && !ProConstants.TASK_STATUS_CANCEL.equals(t.getStatus()))
                    .filter(t -> remainingQty(t).signum() > 0)
                    .collect(Collectors.toList());
            wo.setPendingTaskCount(remaining.size());
            wo.setActionKey(null);
            wo.setActionLabel(null);
            wo.setActionPerm(null);
            wo.setActionOutsourceOrderId(null);
            wo.setCurrentTaskId(null);
            if (remaining.isEmpty())
            {
                continue;
            }
            ProTask current = remaining.get(0);
            wo.setCurrentTaskId(current.getTaskId());
            if ("1".equals(current.getIsOutsource()))
            {
                fillOutsourceAction(wo, current);
            }
            else if (ProConstants.TASK_STATUS_PRODUCING.equals(current.getStatus()))
            {
                // 仅生产中任务可报工
                wo.setActionKey("report");
                wo.setActionLabel("报工");
                wo.setActionPerm("mes:pro:feedback:add");
            }
            else if ((ProConstants.TASK_STATUS_DISPATCHED.equals(current.getStatus())
                    || ProConstants.TASK_STATUS_PAUSED.equals(current.getStatus()))
                    && current.getLeaderId() != null
                    && current.getWorkstationId() != null && current.getWorkstationId() > 0
                    && (admin || userId.equals(current.getLeaderId())
                        || (wo.getOwnerId() != null && userId.equals(wo.getOwnerId()))))
            {
                // 已下发/已停止：工单负责人或当前工序负责人可开工（未下发不展示，等工单开工批量下发）
                setAction(wo, "start", "开工", null);
            }
        }
    }

    /** 外协当前工序 → 移动端主操作按钮（按外协单状态） */
    private void fillOutsourceAction(ProWorkorder wo, ProTask task)
    {
        WmOutsourceOrder q = new WmOutsourceOrder();
        q.setWorkorderId(wo.getWorkorderId());
        q.setProcessId(task.getProcessId());
        List<WmOutsourceOrder> orders = outsourceService.selectList(q);
        WmOutsourceOrder order = orders.stream()
                .filter(o -> !"RECEIVED".equals(o.getStatus()) && !"CLOSED".equals(o.getStatus()))
                .max(Comparator.comparing(WmOutsourceOrder::getOrderId))
                .orElse(null);
        if (order == null)
        {
            return;
        }
        wo.setActionOutsourceOrderId(order.getOrderId());
        String status = order.getStatus();
        if ("DRAFT".equals(status))
        {
            setAction(wo, "outsource_execute", "执行发料", "mes:wm:outsource:execute");
        }
        else if ("VENDOR_RCVD".equals(status) || "PROCESSING".equals(status))
        {
            setAction(wo, "outsource_result", "加工登记", "mes:wm:outsource:agentOps");
        }
        else if ("FINISHED".equals(status))
        {
            setAction(wo, "outsource_ship", "发货回厂", "mes:wm:outsource:agentOps");
        }
        else if ("SHIPPED".equals(status))
        {
            setAction(wo, "outsource_receive", "外协收货登记", "mes:wm:outsource:receive");
        }
    }

    private void setAction(ProWorkorder wo, String key, String label, String perm)
    {
        wo.setActionKey(key);
        wo.setActionLabel(label);
        wo.setActionPerm(perm);
    }

    /** 任务剩余数量 = 计划 - 已产（最小 0） */
    private BigDecimal remainingQty(ProTask task)
    {
        BigDecimal planned = task.getQuantity() == null ? BigDecimal.ZERO : task.getQuantity();
        BigDecimal produced = task.getQuantityProduced() == null ? BigDecimal.ZERO : task.getQuantityProduced();
        return planned.subtract(produced).max(BigDecimal.ZERO);
    }

    /** 回填逾期天数：需求日期早于今天且工单处于待生产/生产中 */
    private void fillOverdueDays(List<ProWorkorder> list)
    {
        LocalDate today = LocalDate.now();
        for (ProWorkorder wo : list)
        {
            if (wo.getRequestDate() == null
                    || (!"PREPARE".equals(wo.getStatus()) && !"PRODUCING".equals(wo.getStatus())))
            {
                continue;
            }
            LocalDate due = wo.getRequestDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            long days = ChronoUnit.DAYS.between(due, today);
            if (days > 0)
            {
                wo.setOverdueDays((int) days);
            }
        }
    }

    /**
     * 工单全部工序任务（按工艺顺序，含状态/负责人/报工人/时间节点），
     * 供移动端工单详情/工序详情页。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/workorderTasks/{workorderCode}")
    public AjaxResult workorderTasks(@PathVariable String workorderCode)
    {
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderCode(workorderCode);
        if (wo == null) {
            return error("未找到工单：" + workorderCode);
        }
        return success(buildWorkorderEntry(wo));
    }

    /**
     * 工单看板：工单头 + 全部工序任务 + 关联单据（报工/检验/外协/领料/收料/入库）汇总与明细。
     * PC 工单详情看板页、APP 工单详情页共用此聚合接口。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/board/{workorderId}")
    public AjaxResult board(@PathVariable Long workorderId)
    {
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderId(workorderId);
        if (wo == null) return error("未找到工单：" + workorderId);
        Map<String, Object> entry = buildWorkorderEntry(wo);
        proWorkorderService.enrichProgress(Collections.singletonList(wo));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("workorder", wo);
        result.put("tasks", entry.get("tasks"));
        result.put("feedback", feedbackDim(workorderId, null, null));
        result.put("inspection", inspectionDim(workorderId, null, null));
        result.put("outsource", outsourceDim(workorderId, null));
        result.put("purchase", purchaseDim(workorderId));
        result.put("issue", issueDim(workorderId, null, null));
        result.put("reservation", reservationDim(workorderId));
        result.put("itemRecpt", itemRecptDim(workorderId));
        result.put("productRecpt", productRecptDim(workorderId));
        return success(result);
    }

    /**
     * 工序看板：单工序任务 + 其工单 + 关联单据（报工/检验/外协/领料）汇总与明细。
     * PC 工序详情看板页、APP 工序详情页共用此聚合接口。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/board/process/{taskId}")
    public AjaxResult processBoard(@PathVariable Long taskId)
    {
        ProTask task = proTaskService.selectProTaskByTaskId(taskId);
        if (task == null) return error("未找到工序任务：" + taskId);
        // 与工单详情一致：标记外协、质检锁态、待确认报工数
        List<ProTask> marked = sortAndMarkTasks(Collections.singletonList(task), Collections.singletonList(task));
        fillPendingFeedbackCount(marked);
        defaultsApplier.apply(marked);
        task = marked.get(0);
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderId(task.getWorkorderId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("task", task);
        result.put("workorder", wo);
        result.put("feedback", feedbackDim(task.getWorkorderId(), taskId, task.getProcessId()));
        result.put("inspection", inspectionDim(task.getWorkorderId(), taskId, task.getProcessId()));
        result.put("outsource", outsourceDim(task.getWorkorderId(), task.getProcessId()));
        result.put("issue", issueDim(task.getWorkorderId(), taskId, task.getProcessId()));
        return success(result);
    }

    /** 备货维度：本工单的库存预占明细 */
    private Map<String, Object> reservationDim(Long workorderId)
    {
        com.ruoyi.system.domain.mes.wm.WmStockReservation q =
                new com.ruoyi.system.domain.mes.wm.WmStockReservation();
        q.setWorkorderId(workorderId);
        List<com.ruoyi.system.domain.mes.wm.WmStockReservation> list = stockReservationService.selectList(q);
        Map<String, Object> dim = new LinkedHashMap<>();
        dim.put("total", list.size());
        dim.put("list", list);
        return dim;
    }

    /** 采购维度：本工单开出的采购单 */
    private Map<String, Object> purchaseDim(Long workorderId)
    {
        PurOrder query = new PurOrder();
        query.setWorkorderId(workorderId);
        List<com.ruoyi.system.domain.mes.pur.vo.PurOrderVO> list = purOrderService.selectPurOrderList(query);
        Map<String, Object> dim = new LinkedHashMap<>();
        dim.put("total", list.size());
        dim.put("list", list);
        return dim;
    }

    /** 报工维度：列表 + 总数 + 待审核数 + 已审核数 */
    private Map<String, Object> feedbackDim(Long workorderId, Long taskId, Long processId)
    {
        com.ruoyi.system.domain.mes.pro.ProFeedback q = new com.ruoyi.system.domain.mes.pro.ProFeedback();
        q.setWorkorderId(workorderId);
        q.setTaskId(taskId);
        q.setProcessId(processId);
        List<com.ruoyi.system.domain.mes.pro.ProFeedback> list = proFeedbackService.selectProFeedbackList(q);
        long pending = list.stream().filter(f -> "PREPARE".equals(f.getStatus())).count();
        long audited = list.stream().filter(f -> "AUDITED".equals(f.getStatus())).count();
        Map<String, Object> m = dim(list);
        m.put("pending", pending);
        m.put("audited", audited);
        return m;
    }

    /** 检验（IPQC）维度：列表 + 总数 */
    private Map<String, Object> inspectionDim(Long workorderId, Long taskId, Long processId)
    {
        QcIpqc q = new QcIpqc();
        q.setWorkorderId(workorderId);
        q.setTaskId(taskId);
        q.setProcessId(processId);
        return dim(ipqcService.selectQcIpqcList(q));
    }

    /** 外协单维度：列表 + 总数 */
    private Map<String, Object> outsourceDim(Long workorderId, Long processId)
    {
        WmOutsourceOrder q = new WmOutsourceOrder();
        q.setWorkorderId(workorderId);
        q.setProcessId(processId);
        return dim(outsourceService.selectList(q));
    }

    /** 领料/发料维度：列表 + 总数（工序看板严格按任务/工序关联，不显示工单级领料单） */
    private Map<String, Object> issueDim(Long workorderId, Long taskId, Long processId)
    {
        WmIssueHeader q = new WmIssueHeader();
        q.setWorkorderId(workorderId);
        q.setTaskId(taskId);
        q.setProcessId(processId);
        return dim(issueHeaderService.selectWmIssueHeaderList(q));
    }

    /** 收料维度：列表 + 总数 */
    private Map<String, Object> itemRecptDim(Long workorderId)
    {
        WmItemRecpt q = new WmItemRecpt();
        q.setWorkorderId(workorderId);
        return dim(itemRecptService.selectWmItemRecptList(q));
    }

    /** 入库维度：列表 + 总数 */
    private Map<String, Object> productRecptDim(Long workorderId)
    {
        WmProductRecpt q = new WmProductRecpt();
        q.setWorkorderId(workorderId);
        return dim(productRecptService.selectWmProductRecptList(q));
    }

    /** 统一维度容器：明细列表 + 总数 */
    private Map<String, Object> dim(List<?> list)
    {
        Map<String, Object> m = new HashMap<>();
        m.put("total", list == null ? 0 : list.size());
        m.put("list", list == null ? Collections.emptyList() : list);
        return m;
    }

    /** 工单详情数据装配：工单 + 全部工序任务（按工艺顺序、标记外协、富化待确认报工数与质检锁态） */
    private Map<String, Object> buildWorkorderEntry(ProWorkorder wo)
    {
        ProTask taskQuery = new ProTask();
        taskQuery.setWorkorderId(wo.getWorkorderId());
        List<ProTask> allTasks = proTaskService.selectProTaskList(taskQuery);
        List<ProTask> sortedTasks = sortAndMarkTasks(allTasks, allTasks);
        fillPendingFeedbackCount(sortedTasks);
        defaultsApplier.apply(sortedTasks);
        Map<String, Object> result = new HashMap<>();
        result.put("workorder", wo);
        result.put("tasks", sortedTasks);
        return result;
    }

    /**
     * 按工艺路线顺序（order_num）排序并标记外协（isOutsource：派工工作站=VENDOR 或 路线工序标记外协）。
     * base 用于取路线ID（任务上冗余值），tasks 为待排序标记的子集/全集。
     */
    private List<ProTask> sortAndMarkTasks(List<ProTask> base, List<ProTask> tasks)
    {
        Long routeId = base.stream().map(ProTask::getRouteId)
                .filter(Objects::nonNull).findFirst().orElse(null);
        List<ProRouteProcess> routeProcesses = routeId == null
                ? Collections.emptyList() : proRouteProcessMapper.selectProRouteProcessByRouteId(routeId);
        Map<Long, ProRouteProcess> rpByProcess = routeProcesses.stream()
                .filter(rp -> rp.getProcessId() != null)
                .collect(Collectors.toMap(ProRouteProcess::getProcessId, rp -> rp, (a, b) -> a));
        List<ProTask> sorted = tasks.stream()
                .sorted(Comparator.comparingInt(t -> routeOrderNum(rpByProcess, t)))
                .collect(Collectors.toList());
        for (ProTask t : sorted)
        {
            // 外协以任务快照为准：任务级可把路线外发工序改为厂内机台，反之亦然
            boolean outsource = ProConstants.WS_CODE_VENDOR.equals(t.getWorkstationCode());
            t.setIsOutsource(outsource ? "1" : "0");
        }
        return sorted;
    }

    /** 工艺顺序号，未配置路线工序时排最后 */
    private int routeOrderNum(Map<Long, ProRouteProcess> rpByProcess, ProTask t)
    {
        ProRouteProcess rp = rpByProcess.get(t.getProcessId());
        return (rp == null || rp.getOrderNum() == null) ? Integer.MAX_VALUE : rp.getOrderNum();
    }

    /**
     * 移动端外协发料入口：按工单编码一次查询外协工序、BOM 发料行、默认厂商、已有外协单（防重）。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:workorder:query')")
    @GetMapping("/outsourceInfo")
    public AjaxResult outsourceInfo(@RequestParam String workorderCode)
    {
        ProOutsourceWorkorderInfoVO info = proWorkorderService.getOutsourceInfoByCode(workorderCode);
        return success(info);
    }

    /**
     * 新增加工单入口：按工单查询工艺路线全部工序（含厂内/外协）、BOM 发料行、扩展属性模板、已有加工单。
     */
    @PreAuthorize("@ss.hasAnyPermi('mes:pro:task:list,mes:wm:outsource:add')")
    @GetMapping("/processInfo/{workorderId}")
    public AjaxResult processInfo(@PathVariable Long workorderId)
    {
        return success(proWorkorderService.getProcessInfoByWorkorderId(workorderId));
    }

    /** 批量查询每个 task 的待审核(PREPARE)报工数，设置到 pendingFeedbackCount */
    private void fillPendingFeedbackCount(List<ProTask> tasks) {
        if (tasks == null || tasks.isEmpty()) return;
        List<Long> taskIds = tasks.stream().map(ProTask::getTaskId).collect(Collectors.toList());
        Map<Long, Integer> countMap = proFeedbackService.countPendingByTaskIds(taskIds);
        for (ProTask t : tasks) {
            Integer c = countMap != null ? countMap.get(t.getTaskId()) : null;
            t.setPendingFeedbackCount(c != null ? c : 0);
        }
    }
}
