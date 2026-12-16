package com.ruoyi.system.service.mes.wm.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.annotation.PostConstruct;
import com.ruoyi.common.core.redis.RedisLockTemplate;
import com.ruoyi.common.enums.OutsourceStatus;
import com.ruoyi.common.enums.TransactionTypeEnum;
import com.ruoyi.common.enums.WmIssueConstants;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;
import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.domain.mes.md.MdVendor;
import com.ruoyi.system.domain.mes.pro.ProCard;
import com.ruoyi.system.domain.mes.pro.ProConstants;
import com.ruoyi.system.domain.mes.pro.ProFeedback;
import com.ruoyi.system.domain.mes.pro.ProMaterialTrace;
import com.ruoyi.system.domain.mes.pro.ProProcess;
import com.ruoyi.system.domain.mes.pro.ProRouteProcess;
import com.ruoyi.system.domain.mes.pro.ProTask;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.ProWorkorderBom;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.system.domain.mes.wm.OutsourceRequest;
import com.ruoyi.system.domain.mes.wm.OutsourceResultRequest;
import com.ruoyi.system.domain.mes.wm.WmBatch;
import com.ruoyi.system.domain.mes.wm.WmOutsourceIssueLine;
import com.ruoyi.system.domain.mes.wm.WmOutsourceOrder;
import com.ruoyi.system.domain.mes.wm.WmOutsourceProcessAttr;
import com.ruoyi.system.domain.mes.wm.WmOutsourceProcessLine;
import com.ruoyi.system.domain.mes.wm.WmOutsourceRecptLine;
import com.ruoyi.system.domain.mes.wm.WmMaterialStock;
import com.ruoyi.system.domain.mes.wm.WmStockInstance;
import com.ruoyi.system.domain.mes.wm.WmTransaction;
import com.ruoyi.system.domain.mes.wm.vo.OutsourceBatchResult;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.mapper.mes.md.MdVendorMapper;
import com.ruoyi.system.mapper.mes.pro.ProCardMapper;
import com.ruoyi.system.mapper.mes.pro.ProFeedbackMapper;
import com.ruoyi.system.mapper.mes.pro.ProMaterialTraceMapper;
import com.ruoyi.system.mapper.mes.pro.ProProcessMapper;
import com.ruoyi.system.mapper.mes.pro.ProRouteProcessMapper;
import com.ruoyi.system.mapper.mes.pro.ProTaskMapper;
import com.ruoyi.system.mapper.mes.pro.ProWorkorderMapper;
import com.ruoyi.system.mapper.mes.wm.WmMaterialStockMapper;
import com.ruoyi.system.mapper.mes.wm.WmOutsourceLineMapper;
import com.ruoyi.system.mapper.mes.wm.WmOutsourceOrderMapper;
import com.ruoyi.system.mapper.mes.wm.WmOutsourceProcessAttrMapper;
import com.ruoyi.system.service.mes.common.MesQuantityService;
import com.ruoyi.system.service.mes.md.IMdItemBatchConfigService;
import com.ruoyi.system.service.mes.md.IMdItemTypeService;
import com.ruoyi.system.service.mes.pro.IProWorkorderDocService;
import com.ruoyi.system.service.mes.pro.IProWorkorderBomService;
import com.ruoyi.system.service.mes.qc.IQcFactoryService;
import com.ruoyi.system.service.mes.qc.IQcGateService;
import com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator;
import com.ruoyi.system.service.mes.wm.IOutsourceService;
import com.ruoyi.system.service.mes.wm.IWmBatchService;
import com.ruoyi.system.service.mes.wm.IWmStockInstanceService;
import com.ruoyi.system.service.mes.wm.IWmTransactionService;
import com.ruoyi.system.service.mes.wm.OutsourceResultStrategy;

/**
 * 通用外协服务实现。
 *
 * 三步流程（发料→录结果→收货）在通用外协框架内实现，
 * 不依赖 WmRollDetail，仅依赖通用 itemId/batchId/warehouseId。
 * 分切等业务通过 OutsourceResultStrategy 注入领域逻辑。
 *
 * @author qixiaoxia
 */
@Service
public class OutsourceServiceImpl implements IOutsourceService
{
    private static final Logger log = LoggerFactory.getLogger(OutsourceServiceImpl.class);

    // 状态常量（来源统一为 OutsourceStatus 枚举，避免散落字符串）
    private static final String STATUS_DRAFT = OutsourceStatus.DRAFT.getCode();
    private static final String STATUS_ISSUED = OutsourceStatus.ISSUED.getCode();
    private static final String STATUS_VENDOR_RCVD = OutsourceStatus.VENDOR_RCVD.getCode();
    private static final String STATUS_PROCESSING = OutsourceStatus.PROCESSING.getCode();
    private static final String STATUS_FINISHED = OutsourceStatus.FINISHED.getCode();
    private static final String STATUS_SHIPPED = OutsourceStatus.SHIPPED.getCode();
    private static final String STATUS_RECEIVED = OutsourceStatus.RECEIVED.getCode();
    private static final String STATUS_CLOSED = OutsourceStatus.CLOSED.getCode();

    // 流转卡状态（qxx_pro_card.status）
    private static final String STATUS_CARD_OUTSOURCING = "OUTSOURCING";
    private static final String STATUS_CARD_ACTIVE = "ACTIVE";
    private static final String STATUS_CARD_COMPLETED = "COMPLETED";
    // 报工状态/来源
    private static final String FEEDBACK_STATUS_AUDITED = "AUDITED";
    private static final String FEEDBACK_SOURCE_OUTSOURCE = "OUTSOURCE";
    private static final String FEEDBACK_CLIENT_PC = "PC";
    // 库存事务来源单据类型
    private static final String SOURCE_DOC_OUTSOURCE = "OUTSOURCE";

    private static final String SOURCE_TYPE_SLITTING = "SLITTING";
    private static final String SOURCE_TYPE_GENERIC = "GENERIC";

    /** 实物实例模式：0 不建实例 */
    private static final String INSTANCE_MODE_NONE = "0";
    /** 收货行来源引用：分切子件实例（录结果时已建档，收货由策略回填库存桶） */
    private static final String SOURCE_REF_STOCK_INSTANCE = "STOCK_INSTANCE";

    /** 单据配置页固定列在 ext_attrs 中的保留键（与前端 ProcessDocCard 保持一致） */
    private static final String[] FIXED_DOC_ATTR_KEYS = { "MATERIAL_CRAFT", "FINISHED_SIZE" };

    /** 代厂商操作权限（内部员工代厂商执行签收/录结果/完成/发货） */
    private static final String AGENT_PERM = "mes:wm:outsource:agentOps";

    /** 无关联工单时的占位 workorderId */
    private static final Long PLACEHOLDER_WORKORDER_ID = 0L;

    @Autowired private RedisLockTemplate lockTemplate;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private WmOutsourceOrderMapper orderMapper;
    @Autowired private WmOutsourceLineMapper lineMapper;
    @Autowired private MdVendorMapper vendorMapper;
    @Autowired private MdItemMapper mdItemMapper;
    @Autowired private MesQuantityService mesQuantityService;
    @Autowired private IWmStockInstanceService stockInstanceService;
    @Autowired private IWmTransactionService transactionService;
    @Autowired private IMdItemBatchConfigService mdItemBatchConfigService;
    @Autowired private IMdItemTypeService mdItemTypeService;
    @Autowired private IWmBatchService wmBatchService;
    @Autowired private ProFeedbackMapper feedbackMapper;
    @Autowired private ProWorkorderMapper workorderMapper;
    @Autowired private ProRouteProcessMapper routeProcessMapper;
    @Autowired private ProProcessMapper processMapper;
    @Autowired private WmOutsourceProcessAttrMapper processAttrMapper;
    @Autowired private com.ruoyi.system.mapper.mes.wm.WmOutsourceProcessLineMapper processLineMapper;
    @Autowired private ProCardMapper cardMapper;
    @Autowired private ProMaterialTraceMapper traceMapper;
    @Autowired private ProTaskMapper proTaskMapper;
    @Autowired private WmMaterialStockMapper materialStockMapper;
    @Autowired private AutoCodeGenerator autoCodeGenerator;
    @Autowired private IProWorkorderDocService workorderDocService;
    @Autowired private IProWorkorderBomService proWorkorderBomService;
    @Autowired private IQcFactoryService qcFactoryService;
    @Autowired private IQcGateService qcGateService;

    private TransactionTemplate txTemplate;

    /** Strategy 注册表：sourceType → strategy */
    private final Map<String, OutsourceResultStrategy> strategyMap = new ConcurrentHashMap<>();

    /** Strategy 注册入口（各业务 @PostConstruct 时调） */
    public void registerStrategy(OutsourceResultStrategy strategy)
    {
        strategyMap.put(strategy.getSourceType(), strategy);
        log.info("外协策略注册: {}", strategy.getSourceType());
    }

    private TransactionTemplate tx()
    {
        if (txTemplate == null) txTemplate = new TransactionTemplate(transactionManager);
        return txTemplate;
    }

    // ════════════════════════════════════════════════════════════════
    // Step 1：创建外协发货单 + 发料扣库存
    // ════════════════════════════════════════════════════════════════

    @Override
    public WmOutsourceOrder createOutsource(OutsourceRequest req)
    {
        validateCreate(req);
        MdVendor vendor = loadSupplier(req);
        return lockTemplate.executeWithResult(resolveCreateLockKey(req), 10,
                () -> tx().execute(status -> doCreate(req, vendor)));
    }

    /** 加工类型是否为厂内加工 */
    private boolean isInside(OutsourceRequest req)
    {
        return "INSIDE".equalsIgnoreCase(req.getSupplierType());
    }

    /** 加工单是否内部加工（INSIDE）：物料不出厂，走生产领料，不发料/收货 */
    private boolean isInsideOrder(WmOutsourceOrder order)
    {
        return order != null && "INSIDE".equalsIgnoreCase(order.getSupplierType());
    }

    /** 内部加工单确认下发：仅改状态与下发时间，不扣库存、不建发料追溯 */
    private WmOutsourceOrder markInsideIssued(WmOutsourceOrder order)
    {
        String operator = SecurityUtils.getUsername();
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(order.getOrderId());
        upd.setStatus(STATUS_ISSUED);
        upd.setIssueTime(DateUtils.getNowDate());
        upd.setIssueTotalQty(BigDecimal.ZERO);
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
        log.info("内部加工单确认下发(不扣库存): orderId={}, orderCode={}", order.getOrderId(), order.getOrderCode());
        return orderMapper.selectOutsourceOrderByOrderId(order.getOrderId());
    }

    /** 内部加工单禁止走外协发料后的厂商环节（签收/录结果/发货/收货） */
    private void assertOutsideOnly(WmOutsourceOrder order, String action)
    {
        if (isInsideOrder(order))
            throw new ServiceException("内部加工单不支持「" + action + "」：物料走生产领料，加工进度请在工单报工，完成后在列表中标记完成");
    }

    /** 加载/校验加工商：外协必填且启用；厂内不校验并清空厂商信息 */
    private MdVendor loadSupplier(OutsourceRequest req)
    {
        if (isInside(req))
        {
            req.setSupplierType("INSIDE");
            req.setVendorId(null);
            req.setVendorCode(null);
            req.setVendorName(null);
            return null;
        }
        req.setSupplierType("OUTSIDE");
        MdVendor vendor = vendorMapper.selectMdVendorByVendorId(req.getVendorId());
        if (vendor == null) throw new ServiceException("外协厂商不存在: " + req.getVendorId());
        req.setVendorCode(vendor.getVendorCode());
        req.setVendorName(vendor.getVendorName());
        return vendor;
    }

    /** 多工序按工单加锁（同工单串行建单）；旧单工序/手工单沿用原锁键 */
    private String resolveCreateLockKey(OutsourceRequest req)
    {
        if (req.getProcessLines() != null && !req.getProcessLines().isEmpty() && req.getWorkorderId() != null)
        {
            return "wm:outsource:create:wo:" + req.getWorkorderId();
        }
        if (req.getWorkorderId() != null && req.getProcessId() != null)
        {
            return "wm:outsource:create:" + req.getWorkorderId() + ":" + req.getProcessId();
        }
        return "wm:outsource:create:vendor:" + req.getVendorId();
    }

    private void validateCreate(OutsourceRequest req)
    {
        if (!isInside(req) && req.getVendorId() == null)
            throw new ServiceException("外协厂商不能为空");
        // 草稿允许先建单后补发料（工单开单页只配置工序/供应商/交期，发料在发料环节补录）
        if (!req.isDraft() && (req.getIssueLines() == null || req.getIssueLines().isEmpty()))
            throw new ServiceException("发料行不能为空");
        if (SecurityUtils.getVendorId() != null)
            throw new ServiceException("外协厂商账号不能创建发货单，仅我方员工可操作");
        if (req.getIssueLines() != null)
        {
            for (WmOutsourceIssueLine line : req.getIssueLines())
            {
                if (line.getItemId() == null) throw new ServiceException("发料行物料不能为空");
                if (line.getQuantity() == null || line.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
                    throw new ServiceException("发料数量必须大于0");
                validateIssueLineInstance(line);
            }
        }
        if (req.getProcessLines() != null && !req.getProcessLines().isEmpty())
        {
            validateProcessLines(req.getWorkorderId(), req.getRouteId(), req.getProcessLines());
            // 单头工序取第一道，兼容旧列表/报工/流转卡字段
            WmOutsourceProcessLine first = req.getProcessLines().get(0);
            req.setProcessId(first.getProcessId());
            req.setProcessCode(first.getProcessCode());
            req.setProcessName(first.getProcessName());
        }
        else
        {
            validateProcessAttrs(req);
        }
        // 直接发货（非草稿）同样要求分切单指定母卷，避免跳过草稿环节绕过校验
        if (!req.isDraft())
        {
            validateSlittingInstanceBound(resolveSourceTypeFor(req), req.getIssueLines());
        }
    }

    /**
     * 多工序行校验：必须关联工单、工序不重复且属于工单路线、计划量非负、
     * 按各工序属性模板校验扩展属性必填项并规范化 JSON。
     */
    private void validateProcessLines(Long workorderId, Long routeId, List<WmOutsourceProcessLine> lines)
    {
        if (workorderId == null) throw new ServiceException("多工序加工单必须关联生产工单");
        Set<Long> routeProcessIds = loadRouteProcessIds(routeId);
        Set<Long> seen = new HashSet<>();
        for (WmOutsourceProcessLine line : lines)
        {
            if (line.getProcessId() == null) throw new ServiceException("工序不能为空");
            if (!seen.add(line.getProcessId()))
                throw new ServiceException("工序「" + line.getProcessName() + "」重复，不能添加多次");
            if (routeProcessIds != null && !routeProcessIds.contains(line.getProcessId()))
                throw new ServiceException("工序「" + line.getProcessName() + "」不属于该工单工艺路线");
            if (line.getPlanQty() != null && line.getPlanQty().compareTo(BigDecimal.ZERO) < 0)
                throw new ServiceException("工序「" + line.getProcessName() + "」计划数量不能小于0");
            validateProcessLineAttrs(line);
        }
    }

    /** 工单路线工序ID集合；路线为空时返回 null（跳过路线归属校验） */
    private Set<Long> loadRouteProcessIds(Long routeId)
    {
        if (routeId == null) return null;
        List<ProRouteProcess> processes = routeProcessMapper.selectProRouteProcessByRouteId(routeId);
        if (processes == null || processes.isEmpty()) return null;
        Set<Long> ids = new HashSet<>();
        for (ProRouteProcess rp : processes)
        {
            if (rp.getProcessId() != null) ids.add(rp.getProcessId());
        }
        return ids;
    }

    /** 工序是否分切：以工序主数据业务类型为准（兼容历史按工序编码识别） */
    private boolean isSlittingProcess(Long processId)
    {
        if (processId == null) return false;
        ProProcess p = processMapper.selectProProcessByProcessId(processId);
        if (p == null) return false;
        if ("SLITTING".equalsIgnoreCase(p.getBizType())) return true;
        return SOURCE_TYPE_SLITTING.equals(p.getProcessCode());
    }

    /** 工序行扩展属性校验：按工序模板校验必填项，非法 JSON 拒绝 */
    private void validateProcessLineAttrs(WmOutsourceProcessLine line)
    {
        // 分切工序不套用工序属性模板（分切规格由厂商录结果时填子件门幅/克重）
        if (isSlittingProcess(line.getProcessId())) return;
        List<WmOutsourceProcessAttr> schema = processAttrMapper.selectByProcessId(
                SecurityUtils.getFactoryId(), line.getProcessId());
        if (schema == null || schema.isEmpty())
        {
            // 无工序模板时不落地扩展属性；但保留单据配置页固定列（材料+工艺/成品尺寸）
            // 等保留键，避免保存工单时被清空
            JSONObject attrs = parseExtAttrs(line.getExtAttrs());
            JSONObject kept = new JSONObject();
            for (String key : FIXED_DOC_ATTR_KEYS)
            {
                if (attrs.containsKey(key)) kept.put(key, attrs.get(key));
            }
            line.setExtAttrs(kept.isEmpty() ? null : kept.toJSONString());
            return;
        }
        JSONObject attrs = parseExtAttrs(line.getExtAttrs());
        for (WmOutsourceProcessAttr attr : schema)
        {
            Object v = attrs.get(attr.getAttrCode());
            if ("1".equals(attr.getRequired())
                    && (v == null || String.valueOf(v).trim().isEmpty()))
            {
                throw new ServiceException("工序「" + line.getProcessName() + "」的「"
                        + attr.getAttrName() + "」不能为空");
            }
        }
        line.setExtAttrs(attrs.isEmpty() ? null : attrs.toJSONString());
    }

    /**
     * 工序动态字段校验与金额计算：非分切工序按工序模板校验必填属性，
     * 金额为空时按 数量*单价 计算。分切保留原有子卷/规格逻辑，不强制模板。
     */
    private void validateProcessAttrs(OutsourceRequest req)
    {
        if (req.getProcessId() == null) return;
        String sourceType = resolveSourceTypeFor(req);
        if (SOURCE_TYPE_SLITTING.equals(sourceType)) return;
        List<WmOutsourceProcessAttr> schema = processAttrMapper.selectByProcessId(
                SecurityUtils.getFactoryId(), req.getProcessId());
        if (schema == null || schema.isEmpty()) return;
        for (WmOutsourceIssueLine line : req.getIssueLines())
        {
            JSONObject attrs = parseExtAttrs(line.getExtAttrs());
            for (WmOutsourceProcessAttr attr : schema)
            {
                Object v = attrs.get(attr.getAttrCode());
                if ("1".equals(attr.getRequired())
                        && (v == null || String.valueOf(v).trim().isEmpty()))
                {
                    throw new ServiceException("工序「" + req.getProcessName() + "」的「"
                            + attr.getAttrName() + "」不能为空");
                }
            }
            line.setExtAttrs(attrs.isEmpty() ? null : attrs.toJSONString());
            if (line.getAmount() == null && line.getUnitPrice() != null)
            {
                line.setAmount(line.getQuantity().multiply(line.getUnitPrice())
                        .setScale(2, java.math.RoundingMode.HALF_UP));
            }
        }
    }

    private JSONObject parseExtAttrs(String extAttrs)
    {
        if (extAttrs == null || extAttrs.trim().isEmpty()) return new JSONObject();
        try
        {
            return JSON.parseObject(extAttrs);
        }
        catch (Exception e)
        {
            throw new ServiceException("工艺明细格式不正确");
        }
    }

    private WmOutsourceOrder doCreate(OutsourceRequest req, MdVendor vendor)
    {
        String operator = SecurityUtils.getUsername();
        boolean draft = req.isDraft();
        // 多工序：先校验同工单内工序是否已有加工单（uk_wo_process 只覆盖单头第一道）
        validateProcessConflict(req);
        WmOutsourceOrder order = buildOrderHeader(req, vendor, operator, draft);
        try
        {
            orderMapper.insertOutsourceOrder(order);
        }
        catch (DuplicateKeyException e)
        {
            // (workorder_id, process_id) 唯一约束：同工序已存在外协单
            throw new ServiceException("该工单工序已存在外协单，不能重复创建");
        }
        persistIssueLines(req, order, operator, draft);
        persistProcessLines(req, order, operator);
        if (!draft) markCardOutsourcing(order);
        log.info("外协{}单创建: orderCode={}, vendor={}, 工序数={}, 行数={}, 总量={}",
                draft ? "发料草稿" : "发货", order.getOrderCode(), req.getVendorName(),
                req.getProcessLines() == null ? 0 : req.getProcessLines().size(),
                req.getIssueLines() == null ? 0 : req.getIssueLines().size(), order.getIssueTotalQty());
        return order;
    }

    /** 同工单内工序唯一性校验：任意已有加工单（单头或工序行）覆盖的工序不允许重复建单 */
    private void validateProcessConflict(OutsourceRequest req)
    {
        if (req.getProcessLines() == null || req.getProcessLines().isEmpty() || req.getWorkorderId() == null) return;
        List<WmOutsourceOrder> existingOrders = orderMapper.selectByWorkorderId(req.getWorkorderId());
        if (existingOrders == null || existingOrders.isEmpty()) return;
        Map<Long, String> existingByProcess = new HashMap<>();
        for (WmOutsourceOrder existing : existingOrders)
        {
            String info = existing.getOrderCode() + "(" + existing.getStatus() + ")";
            if (existing.getProcessId() != null) existingByProcess.putIfAbsent(existing.getProcessId(), info);
            List<WmOutsourceProcessLine> lines = processLineMapper.selectByOrderId(existing.getOrderId());
            if (lines == null) continue;
            for (WmOutsourceProcessLine line : lines)
            {
                if (line.getProcessId() != null) existingByProcess.putIfAbsent(line.getProcessId(), info);
            }
        }
        for (WmOutsourceProcessLine line : req.getProcessLines())
        {
            String info = existingByProcess.get(line.getProcessId());
            if (info != null)
                throw new ServiceException("工序「" + line.getProcessName() + "」已存在加工单 " + info + "，不能重复创建");
        }
    }

    /** 持久化工序行（多工序加工单）；单工序旧请求为空直接跳过 */
    private void persistProcessLines(OutsourceRequest req, WmOutsourceOrder order, String operator)
    {
        List<WmOutsourceProcessLine> lines = req.getProcessLines();
        if (lines == null || lines.isEmpty()) return;
        int seq = 1;
        for (WmOutsourceProcessLine line : lines)
        {
            line.setOrderId(order.getOrderId());
            line.setSeq(seq++);
            line.setCreateBy(operator);
            line.setTaskId(resolveProcessTaskId(order.getWorkorderId(), line.getProcessId()));
        }
        processLineMapper.insertBatch(lines);
    }

    /** 解析工序对应的排产任务（优先生产中，其次非取消任务） */
    private Long resolveProcessTaskId(Long workorderId, Long processId)
    {
        ProTask task = findProcessTask(workorderId, processId);
        return task != null ? task.getTaskId() : null;
    }

    private ProTask findProcessTask(Long workorderId, Long processId)
    {
        if (workorderId == null || processId == null) return null;
        ProTask query = new ProTask();
        query.setWorkorderId(workorderId);
        query.setProcessId(processId);
        List<ProTask> tasks = proTaskMapper.selectProTaskList(query);
        if (tasks == null || tasks.isEmpty()) return null;
        return tasks.stream()
                .filter(t -> ProConstants.TASK_STATUS_PRODUCING.equals(t.getStatus()))
                .findFirst()
                .orElseGet(() -> tasks.stream()
                        .filter(t -> !ProConstants.TASK_STATUS_CANCEL.equals(t.getStatus()))
                        .findFirst().orElse(null));
    }

    /** 构建外协单头（不含发料行） */
    private WmOutsourceOrder buildOrderHeader(OutsourceRequest req, MdVendor vendor, String operator, boolean draft)
    {
        WmOutsourceOrder order = new WmOutsourceOrder();
        order.setOrderCode(autoCodeGenerator.genSerialCode("OUTSOURCE_CODE", null));
        order.setSupplierType(req.getSupplierType() != null ? req.getSupplierType() : "OUTSIDE");
        order.setVendorId(req.getVendorId());
        order.setVendorCode(req.getVendorCode());
        order.setVendorName(req.getVendorName());
        order.setOutsourceFactoryId(vendor != null ? vendor.getOutsourceFactoryId() : null);
        order.setWorkorderId(req.getWorkorderId());
        order.setWorkorderCode(req.getWorkorderCode());
        // 外协单未随请求传入工单号时从工单主数据补齐（工单名称在报工记录里按 workorderId 回查）
        if (req.getWorkorderId() != null && order.getWorkorderCode() == null)
        {
            ProWorkorder wo = workorderMapper.selectProWorkorderByWorkorderId(req.getWorkorderId());
            if (wo != null) order.setWorkorderCode(wo.getWorkorderCode());
        }
        order.setCardId(req.getCardId());
        order.setRouteId(req.getRouteId());
        order.setProcessId(req.getProcessId());
        order.setProcessCode(req.getProcessCode());
        order.setProcessName(req.getProcessName());
        order.setSourceType(resolveSourceTypeFor(req));
        order.setSourceRefId(req.getSourceRefId());
        order.setDocTitle(req.getDocTitle());
        order.setOrderDate(req.getOrderDate() != null ? req.getOrderDate() : DateUtils.getNowDate());
        order.setExpectedDate(req.getExpectedDate());
        order.setPurchaser(StringUtils.isEmpty(req.getPurchaser()) ? operator : req.getPurchaser());
        order.setSourceOrderCode(req.getSourceOrderCode());
        order.setDeliveryAddress(req.getDeliveryAddress());
        order.setStatus(draft ? STATUS_DRAFT : STATUS_ISSUED);
        order.setOperator(operator);
        if (!draft) order.setIssueTime(DateUtils.getNowDate());
        order.setRemark(req.getRemark());
        order.setCreateBy(operator);
        order.setCreateTime(DateUtils.getNowDate());
        BigDecimal totalQty = BigDecimal.ZERO;
        if (req.getIssueLines() != null)
        {
            for (WmOutsourceIssueLine line : req.getIssueLines())
            {
                totalQty = totalQty.add(nvl(line.getQuantity()));
            }
        }
        order.setIssueTotalQty(totalQty);
        return order;
    }

    /** 持久化发料行；非草稿模式同时扣库存写追溯。内部加工不发料，直接跳过 */
    private void persistIssueLines(OutsourceRequest req, WmOutsourceOrder order, String operator, boolean draft)
    {
        if (req.getIssueLines() == null || req.getIssueLines().isEmpty())
        {
            return;
        }
        if (isInsideOrder(order))
        {
            // 内部加工物料不出厂，走生产领料，不落发料行
            return;
        }
        for (WmOutsourceIssueLine line : req.getIssueLines())
        {
            line.setOrderId(order.getOrderId());
            line.setCreateBy(operator);
            line.setCreateTime(DateUtils.getNowDate());
            lineMapper.insertIssueLine(line);
            if (!draft)
            {
                issueOneLine(line, order);
            }
        }
    }

    /**
     * 发料行未指定批次时（batchId 为 null 或 0），按 FIFO 查最早可用库存并回填。
     * 仅在非草稿（直接发货扣料）时调用，保证批次管理物料也能正确扣减。
     *
     * 跨仓回退：草稿行可能预选了一个无库存的仓库（如自动建单默认成品仓），
     * 指定仓查不到批次时按厂内领料 allocateAvailableFifo 的口径跨仓补查，
     * 并把仓库回填为实际命中的库存仓，否则 buildPickTx/loadMaterialStockForUpdate
     * 仍按空仓 6 元组匹配，会误报"库存记录不存在"。
     */
    private void resolveFifoBatchIfMissing(WmOutsourceIssueLine line)
    {
        if (line.getBatchId() != null && line.getBatchId() > 0) return;
        if (line.getItemId() == null) return;
        WmMaterialStock picked = pickFirstAvailableBatch(line.getItemId(), line.getWarehouseId());
        if (picked == null && line.getWarehouseId() != null)
        {
            // 指定仓无可用批次，跨仓 FIFO 回退（与厂内领料口径一致）
            picked = pickFirstAvailableBatch(line.getItemId(), null);
        }
        if (picked != null)
        {
            line.setBatchId(picked.getBatchId());
            line.setBatchCode(picked.getBatchCode());
            // 命中批次所在仓与行上仓库不一致（含行仓为空 / 行仓无库存）时，以实际库存仓为准，
            // 否则后续 buildPickTx 仍按行仓 6 元组查不到库存桶。
            line.setWarehouseId(picked.getWarehouseId());
            line.setWarehouseCode(picked.getWarehouseCode());
            line.setWarehouseName(picked.getWarehouseName());
        }
    }

    /** 查指定物料（可限定仓库）最早一条可用批次库存；无可用返回 null */
    private WmMaterialStock pickFirstAvailableBatch(Long itemId, Long warehouseId)
    {
        List<WmMaterialStock> stocks = materialStockMapper.selectAvailableBatches(
                itemId, warehouseId, WmIssueConstants.QUALITY_NORMAL);
        return (stocks == null || stocks.isEmpty()) ? null : stocks.get(0);
    }

    /**
     * 发料前保证库存可扣。产品/半成品在生产中尚未入库（无库存桶）即需外协发货时，
     * 直接出库会报"库存记录不存在"。此处先补一笔杂项入库（虚拟入库）再正常出库，
     * 库存最终归零、不为负，且事务留痕可追溯：
     * <ul>
     *   <li>无任何可用库存桶 → 虚拟入库整行数量；</li>
     *   <li>有库存但不足 → 仅虚拟入库差额。</li>
     * </ul>
     */
    private void ensureStockForPick(WmOutsourceIssueLine line, WmOutsourceOrder order)
    {
        BigDecimal qty = nvl(line.getQuantity());
        if (qty.compareTo(BigDecimal.ZERO) <= 0) return;
        WmMaterialStock stock = resolvePickStock(line);
        if (stock == null)
        {
            transactionService.processTransaction(buildVirtualInboundTx(line, order, qty, null));
            return;
        }
        BigDecimal onhand = stock.getQuantityOnhand() != null ? stock.getQuantityOnhand() : BigDecimal.ZERO;
        if (onhand.compareTo(qty) < 0)
        {
            transactionService.processTransaction(buildVirtualInboundTx(line, order, qty.subtract(onhand), stock));
        }
    }

    /** 构建虚拟入库事务（MISC_RECPT 正数）：在制品/产品未入库即外协发料时自动补记，6 元组与随后的出库事务一致 */
    private WmTransaction buildVirtualInboundTx(WmOutsourceIssueLine line, WmOutsourceOrder order,
                                                BigDecimal qty, WmMaterialStock stock)
    {
        WmTransaction tx = new WmTransaction();
        tx.setTransactionType(TransactionTypeEnum.MISC_RECPT.getCode());
        tx.setSourceDocType(SOURCE_DOC_OUTSOURCE);
        tx.setSourceDocId(order.getOrderId());
        tx.setSourceDocCode(order.getOrderCode());
        tx.setSourceLineId(line.getLineId() != null ? line.getLineId() : 0L);
        tx.setItemId(line.getItemId());
        tx.setItemCode(line.getItemCode());
        tx.setItemName(line.getItemName());
        tx.setSpecification(line.getSpecification());
        tx.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        tx.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        tx.setQuantity(qty);
        tx.setBatchId(line.getBatchId());
        tx.setBatchCode(line.getBatchCode());
        tx.setWarehouseId(line.getWarehouseId());
        tx.setWarehouseCode(line.getWarehouseCode());
        tx.setWarehouseName(line.getWarehouseName());
        if (stock != null)
        {
            // 沿用命中库存桶的供应商/库位，保证虚拟入库与出库落在同一 6 元组桶上
            tx.setVendorId(stock.getVendorId());
            tx.setLocationId(stock.getLocationId());
            tx.setAreaId(stock.getAreaId());
        }
        tx.setRemark("直发虚拟入库：产品/半成品未入库即外协发料，自动补记");
        tx.setTransactionTime(new Date());
        return tx;
    }

    /**
     * 发料前定位真实库存桶，回填 vendorId。
     *
     * 采购收货按 PO 供应商把原料写入不同 vendor_id 桶（见 WmItemRecptServiceImpl），
     * 而发料事务默认 vendorId=0，loadMaterialStockForUpdate 的 6 元组等值匹配会
     * 因 vendor_id 不一致而查不到桶，误报"库存记录不存在"。这里按 item+batch+warehouse
     * （workorder=0 通用原料、NORMAL）忽略 vendor 定位实际库存行，供 buildPickTx 回填。
     *
     * @return 命中的库存记录；未定位到返回 null（交由后续流程报库存不存在）
     */
    private WmMaterialStock resolvePickStock(WmOutsourceIssueLine line)
    {
        if (line.getItemId() == null || line.getBatchId() == null || line.getWarehouseId() == null)
            return null;
        WmMaterialStock q = new WmMaterialStock();
        q.setItemId(line.getItemId());
        q.setBatchId(line.getBatchId());
        q.setWarehouseId(line.getWarehouseId());
        q.setWorkorderId(0L);
        q.setQualityStatus(WmIssueConstants.QUALITY_NORMAL);
        List<WmMaterialStock> list = materialStockMapper.selectWmMaterialStockList(q);
        if (list == null || list.isEmpty()) return null;
        // 多供应商桶时优先扣有现货的，按最早入库 FIFO
        return list.stream()
                .filter(s -> s.getQuantityOnhand() != null
                        && s.getQuantityOnhand().compareTo(BigDecimal.ZERO) > 0)
                .min(Comparator.comparing(
                        WmMaterialStock::getCreateTime,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(list.get(0));
    }

    /**
     * 派生外协来源类型：调用方未明确指定(空/GENERIC)时，按工序码识别。
     * SLITTING（纸张分切）→ SLITTING；其余默认 GENERIC。
     * 让 OutsourceIssueHelper 等自动建单也能正确标注来源，避免分切单显示为通用、录结果走错策略。
     */
    /**
     * 建单时最终来源类型：显式传入优先；否则按工序编码/工序业务类型识别分切。
     * 工序主数据标了「分切」（biz_type=SLITTING）就按分切单处理，不依赖工序名称或编码。
     */
    private String resolveSourceTypeFor(OutsourceRequest req)
    {
        String resolved = resolveSourceType(req.getSourceType(), req.getProcessCode());
        if (!SOURCE_TYPE_GENERIC.equals(resolved)) return resolved;
        return isSlittingProcess(req.getProcessId()) ? SOURCE_TYPE_SLITTING : resolved;
    }

    public static String resolveSourceType(String sourceType, String processCode)
    {
        if (sourceType != null && !SOURCE_TYPE_GENERIC.equals(sourceType))
            return sourceType;
        if (ProConstants.PROCESS_CODE_SLITTING.equals(processCode))
            return SOURCE_TYPE_SLITTING;
        return sourceType != null ? sourceType : SOURCE_TYPE_GENERIC;
    }

    // ════════════════════════════════════════════════════════════════
    // Step 1.5：执行发料（草稿 DRAFT → 已发料 ISSUED）+ 修改发料行 + 厂商签收
    // ════════════════════════════════════════════════════════════════

    @Override
    public WmOutsourceOrder executeOutsource(Long orderId)
    {
        if (SecurityUtils.getVendorId() != null)
            throw new ServiceException("外协厂商账号不能执行发料，仅我方员工可操作");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> doExecute(orderId)));
    }

    @Override
    public OutsourceBatchResult batchExecuteOutsource(List<Long> orderIds)
    {
        return runBatch(orderIds, "发料", this::executeOutsource);
    }

    private WmOutsourceOrder doExecute(Long orderId)
    {
        WmOutsourceOrder order = loadAndCheck(orderId, STATUS_DRAFT);
        // 内部加工：物料不出厂，走生产领料；加工单只做「确认下发」，不扣库存、不写发料追溯、不推进流转卡外协状态
        if (isInsideOrder(order))
        {
            return markInsideIssued(order);
        }
        // 多工序：以路线最靠后工序作为单头工序上下文（流转卡/追溯指向加工终点）
        applyLastProcessContext(order);
        validateWorkorderStarted(order);
        // 草稿可能在开工前自动生成（cardId 为空），执行时卡已建好，补填 cardId
        // 确保 writeIssueTrace 能写出 MATERIAL_STOCK→CARD 边，避免追溯断链
        ensureCardId(order);
        String operator = SecurityUtils.getUsername();
        List<WmOutsourceIssueLine> lines = lineMapper.selectIssueLinesByOrderId(orderId);
        if (lines == null || lines.isEmpty())
            throw new ServiceException("无发料行，不能执行发料");
        // 发料行必须指定仓库：否则扣料/虚拟入库无法定位库存桶，会直接抛数据库约束错误
        for (WmOutsourceIssueLine line : lines)
        {
            resolveFifoBatchIfMissing(line);
            if (line.getWarehouseId() == null)
                throw new ServiceException("发料行「"
                        + (line.getItemName() != null ? line.getItemName() : line.getItemCode())
                        + "」未指定仓库，请先选择仓库后再执行发料");
        }
        // 分切单：物料有在库实物实例时必须选母卷，否则子件无法追溯到母卷
        validateSlittingInstanceBound(order.getSourceType(), lines);
        // 扣库存 + 写发料追溯（草稿创建时跳过的动作，此处补做）
        for (WmOutsourceIssueLine line : lines)
        {
            issueOneLine(line, order);
        }
        // 单母卷分切单把实例回写单头 sourceRefId，录结果时子件据此挂 parent_instance_id
        bindSlittingSourceInstance(order, lines);
        markCardOutsourcing(order);
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(orderId);
        upd.setStatus(STATUS_ISSUED);
        upd.setIssueTime(DateUtils.getNowDate());
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
        log.info("外协发料执行: orderId={}, orderCode={}", orderId, order.getOrderCode());
        return orderMapper.selectOutsourceOrderByOrderId(orderId);
    }

    @Override
    public void updateIssueLines(Long orderId, List<WmOutsourceIssueLine> lines)
    {
        if (SecurityUtils.getVendorId() != null)
            throw new ServiceException("外协厂商账号不能修改发料行，仅我方员工可操作");
        String lockKey = "wm:outsource:" + orderId;
        lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> { doUpdateIssueLines(orderId, lines); return null; }));
    }

    private void doUpdateIssueLines(Long orderId, List<WmOutsourceIssueLine> lines)
    {
        WmOutsourceOrder order = loadAndCheck(orderId, STATUS_DRAFT);
        // 内部加工无发料环节，忽略发料行编辑（开单页保存时可能带上骨架发料行）
        if (isInsideOrder(order))
        {
            log.info("内部加工单忽略发料行保存: orderId={}", orderId);
            return;
        }
        if (lines == null || lines.isEmpty())
            throw new ServiceException("发料行不能为空");
        String operator = SecurityUtils.getUsername();
        // 先删后插（支持增删行）
        lineMapper.deleteIssueLinesByOrderId(orderId);
        BigDecimal totalQty = BigDecimal.ZERO;
        for (WmOutsourceIssueLine line : lines)
        {
            if (line.getItemId() == null) throw new ServiceException("发料行物料不能为空");
            if (line.getQuantity() == null || line.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
                throw new ServiceException("发料数量必须大于0");
            validateIssueLineInstance(line);
            line.setOrderId(orderId);
            line.setCreateBy(operator);
            line.setCreateTime(DateUtils.getNowDate());
            if (line.getUnitName() == null) {
                line.setUnitName(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "吨");
            }
            lineMapper.insertIssueLine(line);
            totalQty = totalQty.add(line.getQuantity());
        }
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(orderId);
        upd.setIssueTotalQty(totalQty);
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
    }

    @Override
    public void deleteOutsource(Long orderId)
    {
        if (SecurityUtils.getVendorId() != null)
            throw new ServiceException("外协厂商账号不能删除外协单，仅我方员工可操作");
        String lockKey = "wm:outsource:" + orderId;
        lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> { doDeleteOutsource(orderId); return null; }));
    }

    private void doDeleteOutsource(Long orderId)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("外协单不存在");
        if (!STATUS_DRAFT.equals(order.getStatus()))
            throw new ServiceException("仅草稿状态外协单可删除，当前状态：" + order.getStatus());
        // 保留明细：发料行/工序行原样留存，仅主表软删除
        orderMapper.deleteOutsourceOrderByOrderId(orderId);
        log.info("外协草稿单已软删除: orderId={}, orderCode={}", orderId, order.getOrderCode());
    }

    @Override
    public WmOutsourceOrder vendorReceive(Long orderId)
    {
        final boolean agent = assertVendorOrAgent("厂商签收");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10, () -> tx().execute(status -> {
            WmOutsourceOrder order = loadAndCheckVendor(orderId, STATUS_ISSUED);
            assertOutsideOnly(order, "厂商签收");
            String operator = SecurityUtils.getUsername();
            WmOutsourceOrder upd = new WmOutsourceOrder();
            upd.setOrderId(orderId);
            upd.setStatus(STATUS_VENDOR_RCVD);
            upd.setVendorReceiveTime(DateUtils.getNowDate());
            upd.setVendorReceiver(operator);
            upd.setAgentOperator(agent ? operator : null);
            upd.setUpdateBy(operator);
            upd.setUpdateTime(DateUtils.getNowDate());
            orderMapper.updateOutsourceOrder(upd);
            log.info("外协签收: orderId={}, operator={}, agent={}", orderId, operator, agent);
            return orderMapper.selectOutsourceOrderByOrderId(orderId);
        }));
    }

    // ════════════════════════════════════════════════════════════════
    // Step 2：厂商录加工结果 + 手动完成 + 厂商发货
    // ════════════════════════════════════════════════════════════════

    @Override
    public WmOutsourceOrder recordResult(Long orderId, List<WmOutsourceRecptLine> resultLines)
    {
        final boolean agent = assertVendorOrAgent("录入加工结果");
        if (resultLines == null || resultLines.isEmpty())
            throw new ServiceException("至少录入一条加工结果");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> doRecordResult(orderId, resultLines, agent)));
    }

    @Override
    public WmOutsourceOrder recordProcessResult(Long orderId, OutsourceResultRequest req)
    {
        if (req == null || req.getLines() == null || req.getLines().isEmpty())
            throw new ServiceException("至少录入一条加工结果");
        final boolean agent = assertVendorOrAgent("录入加工结果");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> {
                    applyProcessResults(orderId, req.getProcessResults());
                    return doRecordResult(orderId, req.getLines(), agent);
                }));
    }

    /** 回写工序完成数量（仅进度，不参与库存/收货数量） */
    private void applyProcessResults(Long orderId, List<OutsourceResultRequest.ProcessResult> items)
    {
        if (items == null || items.isEmpty()) return;
        Map<Long, WmOutsourceProcessLine> lineMap = new HashMap<>();
        for (WmOutsourceProcessLine line : processLineMapper.selectByOrderId(orderId))
            lineMap.put(line.getLineId(), line);
        for (OutsourceResultRequest.ProcessResult item : items)
        {
            if (item == null || item.getProcessLineId() == null) continue;
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            if (!lineMap.containsKey(item.getProcessLineId()))
                throw new ServiceException("工序行不属于当前加工单: " + item.getProcessLineId());
            processLineMapper.addDoneQty(orderId, item.getProcessLineId(), item.getQuantity());
        }
    }

    private WmOutsourceOrder doRecordResult(Long orderId, List<WmOutsourceRecptLine> resultLines, boolean agent)
    {
        // 状态机：必须厂商已签收(VENDOR_RCVD) 或已在加工中(PROCESSING，补录)；
        // 不再允许 ISSUED 直接跳 PROCESSING，强制厂商先签收留审计链
        WmOutsourceOrder order = loadAndCheckVendorAny(orderId,
                STATUS_VENDOR_RCVD, STATUS_PROCESSING);
        assertOutsideOnly(order, "录入加工结果");
        String operator = SecurityUtils.getUsername();

        List<WmOutsourceIssueLine> issueLines = lineMapper.selectIssueLinesByOrderId(orderId);
        order.setIssueLines(issueLines);

        // 自动补全收货物料/仓库 + 校验每行数量
        for (WmOutsourceRecptLine line : resultLines)
        {
            inheritIssueInfo(line, issueLines);
            validateRecptLine(line);
        }

        // 回调 strategy（分切建子卷等）
        OutsourceResultStrategy strategy = strategyMap.get(order.getSourceType());
        List<WmOutsourceRecptLine> processedLines = strategy != null
                ? strategy.onRecordResult(order, resultLines) : resultLines;
        if (processedLines == null)
            throw new ServiceException("外协结果策略处理异常：未返回收货行");

        // strategy 可能调整数量，重新校验
        for (WmOutsourceRecptLine line : processedLines) validateRecptLine(line);

        // 持久化前先加载历史收货量（按 itemId），用于单品超收校验
        Map<Long, BigDecimal> existingRecptByItem = loadRecptQtyByItem(orderId);

        // 超收/越权物料校验必须在持久化之前：GENERIC 来源收货物料必须严格匹配发料明细，
        // 否则伪造 itemId 的收货行会先撞 NOT NULL 约束而非返回友好错误
        validatePerItemOverReceipt(order.getSourceType(), processedLines, issueLines, existingRecptByItem);

        BigDecimal totalQty = persistRecptLines(processedLines, orderId, operator);
        applyFinishedStatus(order, orderId, totalQty, processedLines, issueLines, operator, existingRecptByItem, agent);
        log.info("外协录结果: orderId={}, 行数={}, 累计={}/{}",
                orderId, processedLines.size(),
                nvl(order.getRecptTotalQty()).add(totalQty), order.getIssueTotalQty());
        return loadFullOrder(orderId);
    }

    /**
     * 收货物料信息继承：单发料行直接继承（分切场景）；
     * 多发料行时收货行必须指定 itemId，且必须在发料行中存在（防错挂物料/批次）。
     */
    private void inheritIssueInfo(WmOutsourceRecptLine line, List<WmOutsourceIssueLine> issueLines)
    {
        if (issueLines == null || issueLines.isEmpty())
            throw new ServiceException("外协单发料行为空，无法录结果");
        if (issueLines.size() == 1)
        {
            WmOutsourceIssueLine sole = issueLines.get(0);
            inheritFromIssue(line, sole);
            return;
        }
        // 多物料：必须指定 itemId
        if (line.getItemId() == null)
            throw new ServiceException("多物料外协请指定每条结果的收货物料");
        WmOutsourceIssueLine matched = issueLines.stream()
                .filter(il -> line.getItemId().equals(il.getItemId()))
                .findFirst().orElse(null);
        if (matched == null)
            throw new ServiceException("收货物料不在发料行中: itemId=" + line.getItemId());
        inheritFromIssue(line, matched);
    }

    private void inheritFromIssue(WmOutsourceRecptLine line, WmOutsourceIssueLine issue)
    {
        if (line.getItemId() == null)
            line.setItemId(issue.getItemId());
        // 物料编码/名称按字段级补全：调用方可能只传 itemId（App 常见），不传 code/name 会撞 NOT NULL
        if (line.getItemCode() == null) line.setItemCode(issue.getItemCode());
        if (line.getItemName() == null) line.setItemName(issue.getItemName());
        if (line.getUnitOfMeasure() == null)
        {
            line.setUnitOfMeasure(issue.getUnitOfMeasure());
            line.setUnitName(issue.getUnitName());
        }
        if (line.getWarehouseId() == null)
        {
            line.setWarehouseId(issue.getWarehouseId());
            line.setWarehouseCode(issue.getWarehouseCode());
            line.setWarehouseName(issue.getWarehouseName());
        }
        // 注：batchId 不自动继承原材料批次——成品有自己的独立批次（resolveRecptBatch）
    }

    /** 校验收货行数量非空且为正 */
    private void validateRecptLine(WmOutsourceRecptLine line)
    {
        if (line.getItemId() == null) throw new ServiceException("收货行物料不能为空");
        if (line.getQuantity() == null) throw new ServiceException("收货数量不能为空");
        if (line.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
            throw new ServiceException("收货数量必须大于0");
    }

    private BigDecimal persistRecptLines(List<WmOutsourceRecptLine> lines, Long orderId, String operator)
    {
        BigDecimal totalQty = BigDecimal.ZERO;
        for (WmOutsourceRecptLine line : lines)
        {
            line.setOrderId(orderId);
            line.setCreateBy(operator);
            line.setCreateTime(DateUtils.getNowDate());
            lineMapper.insertRecptLine(line);
            totalQty = totalQty.add(nvl(line.getQuantity()));
        }
        return totalQty;
    }

    /** 累计收货量（按物料），硬拒绝单品超量；录满则自动 FINISHED，否则 PROCESSING */
    private void applyFinishedStatus(WmOutsourceOrder order, Long orderId, BigDecimal addedQty,
                                     List<WmOutsourceRecptLine> addedLines,
                                     List<WmOutsourceIssueLine> issueLines, String operator,
                                     Map<Long, BigDecimal> existingRecptByItem, boolean agent)
    {
        BigDecimal existing = nvl(order.getRecptTotalQty());
        BigDecimal accumulated = existing.add(addedQty);
        BigDecimal issueQty = nvl(order.getIssueTotalQty());

        // 按物料维度校验超收：同 itemId 历史收货 + 本次新增 > 该物料发料量
        validatePerItemOverReceipt(order.getSourceType(), addedLines, issueLines, existingRecptByItem);

        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(orderId);
        upd.setRecptTotalQty(accumulated);
        if (agent) upd.setAgentOperator(operator);
        // 是否收满的判定按来源类型区分：
        // - SLITTING：母子卷同为 TON，用头部汇总（收货物料不同于发料物料，不能按 itemId 匹配）
        // - GENERIC：按每个发料物料逐项判定，避免跨 UoM 头部求和导致误判 FINISHED
        boolean allReceived = SOURCE_TYPE_SLITTING.equals(order.getSourceType())
                ? isAllReceivedByHeader(issueQty, accumulated)
                : isAllReceivedPerItem(addedLines, issueLines, existingRecptByItem);
        if (allReceived)
        {
            upd.setStatus(STATUS_FINISHED);
            upd.setFinishTime(DateUtils.getNowDate());
            upd.setFinishBy(operator);
        }
        else
        {
            upd.setStatus(STATUS_PROCESSING);
        }
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
    }

    /** SLITTING 收满判定：发料总量 > 0 且累计收货 ≥ 发料总量 */
    private boolean isAllReceivedByHeader(BigDecimal issueQty, BigDecimal accumulated)
    {
        return issueQty.compareTo(BigDecimal.ZERO) > 0 && accumulated.compareTo(issueQty) >= 0;
    }

    /** GENERIC 收满判定：每个发料物料的历史+本次累计收货都 ≥ 该物料发料量 */
    private boolean isAllReceivedPerItem(List<WmOutsourceRecptLine> addedLines,
                                         List<WmOutsourceIssueLine> issueLines,
                                         Map<Long, BigDecimal> existingRecptByItem)
    {
        if (issueLines == null || issueLines.isEmpty()) return false;
        Map<Long, BigDecimal> addedByItem = new HashMap<>();
        if (addedLines != null)
        {
            for (WmOutsourceRecptLine rl : addedLines)
            {
                if (rl.getItemId() == null) continue;
                addedByItem.merge(rl.getItemId(), nvl(rl.getQuantity()), BigDecimal::add);
            }
        }
        for (WmOutsourceIssueLine il : issueLines)
        {
            if (il.getItemId() == null) return false;
            BigDecimal issued = nvl(il.getQuantity());
            if (issued.compareTo(BigDecimal.ZERO) <= 0) continue;
            BigDecimal hist = existingRecptByItem != null
                    ? existingRecptByItem.getOrDefault(il.getItemId(), BigDecimal.ZERO) : BigDecimal.ZERO;
            BigDecimal added = addedByItem.getOrDefault(il.getItemId(), BigDecimal.ZERO);
            if (hist.add(added).compareTo(issued) < 0) return false;
        }
        return true;
    }

    /** 持久化前加载历史收货量（按 itemId 汇总），供单品超收校验 */
    private Map<Long, BigDecimal> loadRecptQtyByItem(Long orderId)
    {
        Map<Long, BigDecimal> result = new HashMap<>();
        List<WmOutsourceRecptLine> history = lineMapper.selectRecptLinesByOrderId(orderId);
        if (history != null)
        {
            for (WmOutsourceRecptLine rl : history)
            {
                if (rl.getItemId() == null) continue;
                result.merge(rl.getItemId(), nvl(rl.getQuantity()), BigDecimal::add);
            }
        }
        return result;
    }

    /**
     * 按物料校验超收：同 itemId 历史+本次累计收货不得超过该物料发料量。
     * SLITTING 来源的子卷产出物料本就不同于发料母卷物料，跳过未匹配项；
     * GENERIC 来源若收货物料不在发料明细中，视为越权/错误提交，直接拒绝（防止厂商提交任意 itemId 绕过超收）。
     */
    private void validatePerItemOverReceipt(String sourceType,
                                            List<WmOutsourceRecptLine> addedLines,
                                            List<WmOutsourceIssueLine> issueLines,
                                            Map<Long, BigDecimal> existingRecptByItem)
    {
        if (addedLines == null || addedLines.isEmpty() || issueLines == null || issueLines.isEmpty()) return;
        boolean slitting = SOURCE_TYPE_SLITTING.equals(sourceType);
        Map<Long, BigDecimal> issueByItem = new HashMap<>();
        for (WmOutsourceIssueLine il : issueLines)
        {
            if (il.getItemId() == null) continue;
            issueByItem.merge(il.getItemId(), nvl(il.getQuantity()), BigDecimal::add);
        }
        Map<Long, BigDecimal> addedByItem = new HashMap<>();
        for (WmOutsourceRecptLine rl : addedLines)
        {
            if (rl.getItemId() == null) continue;
            addedByItem.merge(rl.getItemId(), nvl(rl.getQuantity()), BigDecimal::add);
        }
        for (Map.Entry<Long, BigDecimal> e : addedByItem.entrySet())
        {
            Long itemId = e.getKey();
            BigDecimal issued = issueByItem.getOrDefault(itemId, BigDecimal.ZERO);
            if (issued.compareTo(BigDecimal.ZERO) <= 0)
            {
                // 分切产出子卷物料不同于发料母卷，属正常；其余来源必须严格匹配发料明细
                if (slitting) continue;
                throw new ServiceException("收货物料[" + itemId + "]不在发料明细中，不允许收货");
            }
            BigDecimal hist = existingRecptByItem != null
                    ? existingRecptByItem.getOrDefault(itemId, BigDecimal.ZERO) : BigDecimal.ZERO;
            BigDecimal total = hist.add(e.getValue());
            if (total.compareTo(issued) > 0)
                throw new ServiceException("物料[" + itemId + "]累计收货(" + total + ")超过发料(" + issued + ")");
        }
    }

    @Override
    public WmOutsourceOrder complete(Long orderId)
    {
        WmOutsourceOrder existing = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (existing == null) throw new ServiceException("外协单不存在: " + orderId);
        // 内部加工：无厂商、无收货行，下发后可直接标记完工
        if (isInsideOrder(existing))
        {
            String insideLockKey = "wm:outsource:" + orderId;
            return lockTemplate.executeWithResult(insideLockKey, 10,
                    () -> tx().execute(status -> doInsideComplete(orderId)));
        }
        final boolean agent = assertVendorOrAgent("加工完成");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10, () -> tx().execute(status -> {
            WmOutsourceOrder order = loadAndCheckVendor(orderId, STATUS_PROCESSING);
            List<WmOutsourceRecptLine> recptLines = lineMapper.selectRecptLinesByOrderId(orderId);
            if (recptLines == null || recptLines.isEmpty())
                throw new ServiceException("请先录入加工结果再完成");
            String operator = SecurityUtils.getUsername();
            WmOutsourceOrder upd = new WmOutsourceOrder();
            upd.setOrderId(orderId);
            upd.setStatus(STATUS_FINISHED);
            upd.setFinishTime(DateUtils.getNowDate());
            upd.setFinishBy(operator);
            upd.setAgentOperator(agent ? operator : null);
            upd.setUpdateBy(operator);
            upd.setUpdateTime(DateUtils.getNowDate());
            orderMapper.updateOutsourceOrder(upd);
            log.info("外协厂商完成: orderId={}, operator={}", orderId, operator);
            return orderMapper.selectOutsourceOrderByOrderId(orderId);
        }));
    }

    /** 内部加工单完工：已下发/加工中 → 已完成（不入库、不建报工） */
    private WmOutsourceOrder doInsideComplete(Long orderId)
    {
        loadAndCheckAny(orderId, STATUS_ISSUED, STATUS_PROCESSING);
        String operator = SecurityUtils.getUsername();
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(orderId);
        upd.setStatus(STATUS_FINISHED);
        upd.setFinishTime(DateUtils.getNowDate());
        upd.setFinishBy(operator);
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
        log.info("内部加工单完工: orderId={}, operator={}", orderId, operator);
        return orderMapper.selectOutsourceOrderByOrderId(orderId);
    }

    @Override
    public WmOutsourceOrder ship(Long orderId)
    {
        final boolean agent = assertVendorOrAgent("发货回厂");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10, () -> tx().execute(status -> {
            WmOutsourceOrder order = loadAndCheckVendor(orderId, STATUS_FINISHED);
            assertOutsideOnly(order, "发货回厂");
            String operator = SecurityUtils.getUsername();
            WmOutsourceOrder upd = new WmOutsourceOrder();
            upd.setOrderId(orderId);
            upd.setStatus(STATUS_SHIPPED);
            upd.setShipTime(DateUtils.getNowDate());
            upd.setShipBy(operator);
            upd.setAgentOperator(agent ? operator : null);
            upd.setUpdateBy(operator);
            upd.setUpdateTime(DateUtils.getNowDate());
            orderMapper.updateOutsourceOrder(upd);
            // 厂商发货 = 物料到厂，按收货行生成来料检验单（PENDING），我方收货前需判定合格
            List<WmOutsourceRecptLine> recptLines = lineMapper.selectRecptLinesByOrderId(orderId);
            if (recptLines != null && !recptLines.isEmpty())
            {
                qcFactoryService.generateIqcForOutsource(order, recptLines);
            }
            log.info("外协厂商发货: orderId={}, operator={}", orderId, operator);
            return orderMapper.selectOutsourceOrderByOrderId(orderId);
        }));
    }

    // ════════════════════════════════════════════════════════════════
    // Step 3：我方收货（入库 + 建报工 + 追溯 + 推进卡）
    // ════════════════════════════════════════════════════════════════

    @Override
    public WmOutsourceOrder receiveOutsource(Long orderId)
    {
        if (SecurityUtils.getVendorId() != null)
            throw new ServiceException("外协厂商账号不能收货，仅我方员工可操作");
        String lockKey = "wm:outsource:" + orderId;
        return lockTemplate.executeWithResult(lockKey, 10,
                () -> tx().execute(status -> doReceive(orderId)));
    }

    @Override
    public OutsourceBatchResult batchReceiveOutsource(List<Long> orderIds)
    {
        return runBatch(orderIds, "收货", this::receiveOutsource);
    }

    /**
     * 批量执行模板：逐单独立事务+独立 Redis 锁（已封装在 action 内），
     * 单条失败不影响其他单，失败原因汇总返回。外层不加事务。
     */
    private OutsourceBatchResult runBatch(List<Long> orderIds, String actionName,
                                          java.util.function.Consumer<Long> action)
    {
        OutsourceBatchResult result = new OutsourceBatchResult();
        if (orderIds == null || orderIds.isEmpty())
            return result;
        result.setTotal(orderIds.size());
        int success = 0;
        for (Long orderId : orderIds)
        {
            try
            {
                action.accept(orderId);
                success++;
            }
            catch (Exception e)
            {
                String code = resolveOrderCode(orderId);
                result.getFailures().add(new OutsourceBatchResult.FailItem(
                        orderId, code, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
                log.warn("外协批量{}失败: orderId={}, reason={}", actionName, orderId, e.getMessage());
            }
        }
        result.setSuccess(success);
        result.setFailed(orderIds.size() - success);
        log.info("外协批量{}完成: total={}, success={}, failed={}",
                actionName, result.getTotal(), result.getSuccess(), result.getFailed());
        return result;
    }

    private String resolveOrderCode(Long orderId)
    {
        try
        {
            WmOutsourceOrder o = orderMapper.selectOutsourceOrderByOrderId(orderId);
            return o != null ? o.getOrderCode() : "#" + orderId;
        }
        catch (Exception e)
        {
            return "#" + orderId;
        }
    }

    private WmOutsourceOrder doReceive(Long orderId)
    {
        // 严格状态机：必须厂商完工+发货（SHIPPED）后我方才能收货
        WmOutsourceOrder order = loadAndCheck(orderId, STATUS_SHIPPED);
        assertOutsideOnly(order, "收货");
        // 多工序：报工/流转卡以路线最靠后工序为上下文，其余工序通过工序行逐道推进
        applyLastProcessContext(order);
        String operator = SecurityUtils.getUsername();

        // cardId 补填：外协发料时卡可能还没建（工单未开工），收货时卡应已存在
        ensureCardId(order);

        List<WmOutsourceRecptLine> recptLines = lineMapper.selectRecptLinesByOrderId(orderId);
        if (recptLines == null || recptLines.isEmpty())
            throw new ServiceException("无收货行，请先让厂商录入加工结果");

        // 来料质检门：绑定了 IQC 模板的物料必须 COMPLETED+PASS/让步 才能收货入库
        qcGateService.assertOutsourceReceivable(order, recptLines);

        // 逐行解析/生成成品独立批次（不沿用原材料批次），写回收货行，并捕获入库事务
        // （processTransaction 返回的 tx 携带实际影响的 materialStockId，用于写追溯边）
        Map<Long, WmTransaction> recptTxByLine = new HashMap<>();
        for (WmOutsourceRecptLine line : recptLines)
        {
            resolveRecptBatch(line, order, operator);
            WmTransaction recptTx = transactionService.processTransaction(buildRecptTx(line, order));
            recptTxByLine.put(line.getLineId(), recptTx);
        }
        // 逐实物实例建档（强制逐件/自动单实例）：收货即落件，库存辅助数量按在库件数刷新
        createRecptInstances(order, recptLines, recptTxByLine);

        // 建报工
        Long feedbackId = createFeedback(order, recptLines, operator);

        // 写收货追溯：
        //   ① 流转卡/工单 → 报工（外协加工边，把外协报工挂回生产主链）
        //   ② 外协单 → 报工（供应商交付，外协单为作用域锚点）
        //   ③ 报工 → 成品库存（入库边，避免入库后库存成为追溯孤儿）
        writeCardFeedbackTrace(order, feedbackId);
        for (WmOutsourceRecptLine line : recptLines)
        {
            writeRecptTrace(line, order, feedbackId);
            WmTransaction recptTx = recptTxByLine.get(line.getLineId());
            if (recptTx != null && recptTx.getMaterialStockId() != null)
            {
                writeStockinTrace(line, order, feedbackId, recptTx);
            }
        }
        // 分切单补写物料转换边：MATERIAL_STOCK(母卷) ─SLIT→ MATERIAL_STOCK(子卷)
        // 让追溯图直接体现「一卷纸切成了哪些料」，而非仅通过 CARD/FB 间接关联
        if (SOURCE_TYPE_SLITTING.equals(order.getSourceType()))
        {
            writeSlitTransformTraces(order, feedbackId, recptLines, recptTxByLine);
        }

        // 回调 strategy（分切子卷→IN_STOCK 等）；传入收货行→库存ID映射供策略回填领域对象
        OutsourceResultStrategy strategy = strategyMap.get(order.getSourceType());
        if (strategy != null)
        {
            Map<Long, Long> stockIdByLineId = new HashMap<>();
            for (Map.Entry<Long, WmTransaction> e : recptTxByLine.entrySet())
            {
                if (e.getValue() != null && e.getValue().getMaterialStockId() != null)
                    stockIdByLineId.put(e.getKey(), e.getValue().getMaterialStockId());
            }
            strategy.onReceive(order, recptLines, feedbackId, stockIdByLineId);
        }

        // 推进任务状态：外协收货 → 任务 COMPLETED + 累加产量（失败将回滚收货事务）
        advanceProcessTasks(order, recptLines, operator);

        // 流转卡恢复/推进（只前进不回退）。
        // 外协单创建早于开工建卡时单上 cardId 为空，发料标记与收货推进都会被跳过：
        // 收货时按工单回补卡关联（仅取 ACTIVE 卡，避免干扰其它外协单占用的卡），
        // 补走 OUTSOURCING 标记（对已标记卡幂等无副作用）后推进，与发料即关联的卡链路一致
        resolveOrderCardIfAbsent(order);
        if (order.getCardId() != null)
        {
            markCardOutsourcing(order);
            advanceCard(order, feedbackId, operator);
        }

        // 订单 → RECEIVED（回补的 cardId 随之一并落库，后续操作不再缺关联）
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(orderId);
        upd.setStatus(STATUS_RECEIVED);
        upd.setFeedbackId(feedbackId);
        upd.setCardId(order.getCardId());
        upd.setReceiveTime(DateUtils.getNowDate());
        upd.setUpdateBy(operator);
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);

        log.info("外协收货完成: orderId={}, feedbackId={}", orderId, feedbackId);
        return loadFullOrder(orderId);
    }

    /**
     * 解析收货行成品批次：物料启用批次管理时，按 (物料+厂商+生产日期+有效期+批号)
     * 查重或新建独立成品批次，写回 batchId/batchCode 并持久化收货行。
     * 厂商未填日期时用当天兜底。未启用批次管理则跳过。
     */
    private void resolveRecptBatch(WmOutsourceRecptLine line, WmOutsourceOrder order, String operator)
    {
        if (line.getBatchId() != null) return; // 已带批次（如分切策略生成），不重复生成
        WmBatch param = new WmBatch();
        param.setItemId(line.getItemId());
        param.setItemCode(line.getItemCode());
        param.setItemName(line.getItemName());
        param.setSpecification(line.getSpecification());
        param.setVendorId(order.getVendorId());
        param.setVendorCode(order.getVendorCode());
        param.setVendorName(order.getVendorName());
        param.setProduceDate(line.getProduceDate() != null ? line.getProduceDate() : DateUtils.getNowDate());
        param.setExpireDate(line.getExpireDate());
        param.setLotNumber(line.getLotNumber());
        WmBatch generated = wmBatchService.getOrGenerateBatchCode(param);
        if (generated != null)
        {
            line.setBatchId(generated.getBatchId());
            line.setBatchCode(generated.getBatchCode());
        }
        line.setUpdateBy(operator);
        line.setUpdateTime(DateUtils.getNowDate());
        int updated = lineMapper.updateRecptLine(line);
        if (updated == 0)
            throw new ServiceException("收货行批次写回失败(行可能已被删除或工厂不匹配): lineId=" + line.getLineId());
    }

    // ════════════════════════════════════════════════════════════════
    // 查询
    // ════════════════════════════════════════════════════════════════

    @Override
    public List<WmOutsourceOrder> selectList(WmOutsourceOrder query)
    {
        Long vendorId = currentVendorIdOrNull();
        if (vendorId != null) query.setVendorId(vendorId);
        return orderMapper.selectOutsourceOrderList(query);
    }

    @Override
    public WmOutsourceOrder selectByOrderId(Long orderId)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) return null;
        // 厂商只能看自己的
        Long vendorId = currentVendorIdOrNull();
        if (vendorId != null && !vendorId.equals(order.getVendorId()))
            throw new ServiceException("无权查看此外协单");
        order.setIssueLines(lineMapper.selectIssueLinesByOrderId(orderId));
        order.setRecptLines(lineMapper.selectRecptLinesByOrderId(orderId));
        order.setProcessLines(processLineMapper.selectByOrderId(orderId));
        return order;
    }

    /**
     * 发料明细默认值：按工单 工序BOM（本单涉及工序）+ 产品级BOM 生成默认发料行，
     * 无 BOM 行时退回产品本身；并按 FIFO 预填仓库/批次。仅生成建议值，不落库，前端可增删改后再保存发料行。
     */
    @Override
    public com.ruoyi.system.domain.mes.wm.vo.OutsourceIssueDefaultsVO buildIssueDefaults(Long orderId)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("加工单不存在");
        com.ruoyi.system.domain.mes.wm.vo.OutsourceIssueDefaultsVO vo =
                new com.ruoyi.system.domain.mes.wm.vo.OutsourceIssueDefaultsVO();
        // 内部加工不发料（物料走生产领料），不提供默认发料行
        if (isInsideOrder(order)) return vo;
        List<WmOutsourceIssueLine> lines = new ArrayList<>();
        Set<Long> addedItemIds = new HashSet<>();
        if (order.getWorkorderId() != null)
        {
            ProWorkorder wo = workorderMapper.selectProWorkorderByWorkorderId(order.getWorkorderId());
            if (wo != null)
            {
                vo.setProductId(wo.getProductId());
                vo.setProductCode(wo.getProductCode());
                vo.setProductName(wo.getProductName());
                vo.setProductSpecification(wo.getProductSpc());
                vo.setProductUnitOfMeasure(wo.getUnitOfMeasure());
                vo.setProductUnitName(wo.getUnitName());
                vo.setProductQuantity(wo.getQuantity());
                Set<Long> processIds = collectOrderProcessIds(orderId, order);
                List<ProWorkorderBom> boms = proWorkorderBomService
                        .selectProWorkorderBomByWorkorderId(wo.getWorkorderId());
                if (boms != null)
                {
                    for (ProWorkorderBom bom : boms)
                    {
                        if (bom.getItemId() == null) continue;
                        // 产品级 BOM(processId 为空) 与 本单涉及工序的 BOM 都计入
                        if (bom.getProcessId() != null && !processIds.contains(bom.getProcessId())) continue;
                        if (!addedItemIds.add(bom.getItemId())) continue;
                        lines.add(buildDefaultIssueLine(bom.getItemId(), bom.getItemCode(), bom.getItemName(),
                                bom.getItemSpc(), bom.getUnitOfMeasure(), bom.getUnitName(), bom.getTotalQuantity()));
                    }
                }
                // 工单没有可用 BOM 行时才默认带产品本身（有 BOM 时按 BOM 发料，产品本体可由弹窗按钮手动加入）
                if (lines.isEmpty() && wo.getProductId() != null && addedItemIds.add(wo.getProductId()))
                {
                    lines.add(buildDefaultIssueLine(wo.getProductId(), wo.getProductCode(), wo.getProductName(),
                            wo.getProductSpc(), wo.getUnitOfMeasure(), wo.getUnitName(), wo.getQuantity()));
                }
            }
        }
        vo.setLines(lines);
        return vo;
    }

    /** 加工单涉及工序ID集合：单头工序 + 多工序行 */
    private Set<Long> collectOrderProcessIds(Long orderId, WmOutsourceOrder order)
    {
        Set<Long> ids = new HashSet<>();
        if (order.getProcessId() != null) ids.add(order.getProcessId());
        List<WmOutsourceProcessLine> processLines = processLineMapper.selectByOrderId(orderId);
        if (processLines != null)
        {
            for (WmOutsourceProcessLine line : processLines)
            {
                if (line.getProcessId() != null) ids.add(line.getProcessId());
            }
        }
        return ids;
    }

    /** 构造默认发料行并按 FIFO 预填仓库/批次（查不到库存时留空，由发料环节选择） */
    private WmOutsourceIssueLine buildDefaultIssueLine(Long itemId, String itemCode, String itemName,
            String specification, String unitOfMeasure, String unitName, BigDecimal quantity)
    {
        WmOutsourceIssueLine line = new WmOutsourceIssueLine();
        line.setItemId(itemId);
        line.setItemCode(itemCode);
        line.setItemName(itemName);
        line.setSpecification(specification);
        line.setUnitOfMeasure(unitOfMeasure);
        line.setUnitName(unitName);
        line.setQuantity(quantity != null ? quantity : BigDecimal.ZERO);
        WmMaterialStock stock = pickFirstAvailableBatch(itemId, null);
        if (stock != null)
        {
            line.setWarehouseId(stock.getWarehouseId());
            line.setWarehouseCode(stock.getWarehouseCode());
            line.setWarehouseName(stock.getWarehouseName());
            line.setBatchId(stock.getBatchId());
            line.setBatchCode(stock.getBatchCode());
        }
        return line;
    }

    /**
     * 一期人工改状态：加工单状态只做标记，不做流转校验。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public WmOutsourceOrder changeStatus(Long orderId, String status, String reason)
    {
        if (status == null || status.trim().isEmpty())
        {
            throw new ServiceException("目标状态不能为空");
        }
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("加工单不存在");

        WmOutsourceOrder patch = new WmOutsourceOrder();
        patch.setOrderId(orderId);
        patch.setStatus(status.trim());
        patch.setUpdateBy(SecurityUtils.getUsername());
        patch.setUpdateTime(DateUtils.getNowDate());
        if (reason != null && !reason.trim().isEmpty())
        {
            patch.setRemark(reason.trim());
        }
        orderMapper.updateOutsourceOrder(patch);
        return orderMapper.selectOutsourceOrderByOrderId(orderId);
    }

    /**
     * 取消加工单：非终态（已收货/已关闭）→ CLOSED，取消原因写入备注留痕。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public WmOutsourceOrder cancelOutsource(Long orderId, String reason)
    {
        if (reason == null || reason.trim().isEmpty())
        {
            throw new ServiceException("请填写取消原因");
        }
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("加工单不存在");
        if (STATUS_RECEIVED.equals(order.getStatus()) || STATUS_CLOSED.equals(order.getStatus()))
        {
            throw new ServiceException("已收货/已关闭的加工单不可取消");
        }
        WmOutsourceOrder patch = new WmOutsourceOrder();
        patch.setOrderId(orderId);
        patch.setStatus(STATUS_CLOSED);
        patch.setRemark("取消原因：" + reason.trim());
        patch.setUpdateBy(SecurityUtils.getUsername());
        patch.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(patch);
        return orderMapper.selectOutsourceOrderByOrderId(orderId);
    }

    @Override
    public java.util.List<WmOutsourceProcessLine> selectProcessLines(Long orderId)
    {
        return processLineMapper.selectByOrderId(orderId);
    }

    /** 覆盖保存工序行：先删后插，首道工序回写单头 process_id/name 兼容旧逻辑 */
    @Override
    public void saveProcessLines(Long orderId, java.util.List<WmOutsourceProcessLine> lines)
    {
        lockTemplate.execute("wm:outsource:" + orderId, () ->
                tx().execute(status -> { doSaveProcessLines(orderId, lines); return null; }));
    }

    private void doSaveProcessLines(Long orderId, List<WmOutsourceProcessLine> lines)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("加工单不存在");
        if (!STATUS_DRAFT.equals(order.getStatus()))
            throw new ServiceException("仅草稿状态的加工单可编辑工序明细");

        if (lines != null && !lines.isEmpty())
        {
            validateProcessLines(order.getWorkorderId(), order.getRouteId(), lines);
        }

        processLineMapper.deleteByOrderId(orderId);
        if (lines == null || lines.isEmpty()) return;

        int seq = 1;
        for (WmOutsourceProcessLine line : lines)
        {
            line.setOrderId(orderId);
            line.setSeq(seq++);
            line.setCreateBy(SecurityUtils.getUsername());
            line.setTaskId(resolveProcessTaskId(order.getWorkorderId(), line.getProcessId()));
        }
        processLineMapper.insertBatch(lines);

        WmOutsourceProcessLine first = lines.get(0);
        WmOutsourceOrder patch = new WmOutsourceOrder();
        patch.setOrderId(orderId);
        patch.setProcessId(first.getProcessId());
        patch.setProcessCode(first.getProcessCode());
        patch.setProcessName(first.getProcessName());
        patch.setUpdateBy(SecurityUtils.getUsername());
        patch.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(patch);
    }

    // ════════════════════════════════════════════════════════════════
    // 私有辅助
    // ════════════════════════════════════════════════════════════════

    private WmOutsourceOrder loadAndCheck(Long orderId, String expectStatus)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("外协单不存在: " + orderId);
        if (!expectStatus.equals(order.getStatus()))
            throw new ServiceException("外协单状态非" + expectStatus + "(当前:" + order.getStatus() + ")，不能操作");
        return order;
    }

    /**
     * 发料前校验工单已开工：未开工则无流转卡，投料 trace 会断链。
     * 无关联工单的外协单（workorderId 为空或占位 0）跳过。
     */
    private void validateWorkorderStarted(WmOutsourceOrder order)
    {
        Long wid = order.getWorkorderId();
        if (wid == null || PLACEHOLDER_WORKORDER_ID.equals(wid)) return;
        ProWorkorder wo = workorderMapper.selectProWorkorderByWorkorderId(wid);
        if (wo == null)
            throw new ServiceException("关联工单不存在: " + wid);
        if (!ProConstants.WORKORDER_STATUS_PRODUCING.equals(wo.getStatus()))
            throw new ServiceException("工单[" + wo.getWorkorderCode() + "]尚未开工（当前状态："
                    + wo.getStatus() + "），请先开工后再执行外协发料");
    }

    private WmOutsourceOrder loadAndCheckAny(Long orderId, String... expectStatuses)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("外协单不存在: " + orderId);
        boolean ok = false;
        for (String s : expectStatuses) if (s.equals(order.getStatus())) { ok = true; break; }
        if (!ok)
            throw new ServiceException("外协单状态不允许此操作(当前:" + order.getStatus() + ")");
        return order;
    }

    private WmOutsourceOrder loadAndCheckVendor(Long orderId, String expectStatus)
    {
        WmOutsourceOrder order = loadAndCheck(orderId, expectStatus);
        return checkVendorOwnership(order);
    }

    private WmOutsourceOrder loadAndCheckVendorAny(Long orderId, String... expectStatuses)
    {
        WmOutsourceOrder order = loadAndCheckAny(orderId, expectStatuses);
        return checkVendorOwnership(order);
    }

    private WmOutsourceOrder checkVendorOwnership(WmOutsourceOrder order)
    {
        Long vendorId = currentVendorIdOrNull();
        if (vendorId != null && !vendorId.equals(order.getVendorId()))
            throw new ServiceException("无权操作此外协单");
        return order;
    }

    /**
     * 校验代厂商动作执行人：外协厂商本人，或具备「代厂商操作」权限的内部员工。
     * 内部员工代办时要求写 agent_operator，便于审计区分本人/代录。
     *
     * @return true=内部员工代操作；false=厂商本人
     */
    private boolean assertVendorOrAgent(String actionName)
    {
        if (SecurityUtils.getVendorId() != null) return false;
        if (!SecurityUtils.hasPermi(AGENT_PERM))
            throw new ServiceException("仅外协厂商本人或具备「代厂商操作」权限的内部员工可执行" + actionName);
        return true;
    }

    private Long currentVendorIdOrNull()
    {
        // 无认证上下文（内部/系统调用）时返回 null；认证存在但取 vendorId 失败应传播，
        // 避免把认证基础设施异常误判为"内部员工"而绕过厂商权限校验。
        if (org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication() == null)
            return null;
        return SecurityUtils.getVendorId();
    }

    /** 构建发料扣库存事务（ISSUE_OUT 负数） */
    /**
     * 单行发料：绑定母卷实例时先扣实例剩余、再按实例所属库存桶出库；
     * 未绑定实例保持原逻辑（FIFO 批次 + 产品未入库时虚拟入库）。
     */
    private void issueOneLine(WmOutsourceIssueLine line, WmOutsourceOrder order)
    {
        WmMaterialStock instanceStock = deductInstanceIfBound(line, order);
        if (instanceStock == null)
        {
            // 草稿行可能未指定批次，FIFO 自动解析最早可用批次
            resolveFifoBatchIfMissing(line);
            // 在制品/产品未入库即外发：先虚拟入库补齐，再正常出库
            ensureStockForPick(line, order);
        }
        WmTransaction pickTx = buildPickTx(line, order);
        if (instanceStock != null)
        {
            // 实例所属桶可能带 workorder/供应商维度，覆盖为实例实际桶，避免 6 元组匹配到别的桶
            applyStockContext(pickTx, instanceStock);
            pickTx.setInstanceId(line.getInstanceId());
            pickTx.setInstanceCode(line.getInstanceCode());
        }
        transactionService.processTransaction(pickTx);
        if (instanceStock != null && instanceStock.getMaterialStockId() != null)
        {
            // 实例已扣减：库存桶的辅助数量按「在库实例数」重算（卷/根/桶）
            transactionService.refreshInstanceAuxQuantity(instanceStock.getMaterialStockId());
        }
        writeIssueTrace(line, order, pickTx.getMaterialStockId());
    }

    /**
     * 发料行绑定实物实例时扣减实例剩余量，返回实例所属库存记录（用于精确扣桶）。
     * 剩余量不足由 adjustRemaining 抛业务异常，整单回滚。
     */
    private WmMaterialStock deductInstanceIfBound(WmOutsourceIssueLine line, WmOutsourceOrder order)
    {
        if (line.getInstanceId() == null) return null;
        WmStockInstance instance = stockInstanceService.selectWmStockInstanceById(line.getInstanceId());
        if (instance == null) throw new ServiceException("实物实例不存在：" + line.getInstanceId());
        if (line.getItemId() != null && !line.getItemId().equals(instance.getItemId()))
            throw new ServiceException("实物实例[" + instance.getInstanceCode() + "]与发料物料不符");
        BigDecimal qty = toBaseQuantity(line);
        WmStockInstance updated = stockInstanceService.adjustRemaining(line.getInstanceId(), qty.negate(),
                null, order.getWorkorderId(), order.getWorkorderCode());
        line.setInstanceCode(updated.getInstanceCode());
        if (instance.getMaterialStockId() == null)
            throw new ServiceException("实物实例[" + instance.getInstanceCode() + "]未关联库存记录，不能发料");
        WmMaterialStock stock = materialStockMapper.selectMaterialStockForUpdateById(instance.getMaterialStockId());
        if (stock == null)
            throw new ServiceException("实物实例[" + instance.getInstanceCode() + "]所属库存记录不存在");
        return stock;
    }

    /** 发料数量折算到物料主单位（实例剩余量按主单位记录） */
    private BigDecimal toBaseQuantity(WmOutsourceIssueLine line)
    {
        BigDecimal qty = nvl(line.getQuantity());
        if (line.getItemId() == null) return qty;
        MdItem item = mdItemMapper.selectMdItemById(line.getItemId());
        return mesQuantityService.toBaseQty(qty, line.getUnitOfMeasure(), item);
    }

    /**
     * 发料行实例校验：存在性、物料一致性、剩余量是否够本次发料；
     * 顺带回填实例编号与批次/仓库快照，草稿列表也能看到母卷信息。
     */
    private void validateIssueLineInstance(WmOutsourceIssueLine line)
    {
        if (line.getInstanceId() == null) return;
        WmStockInstance instance = stockInstanceService.selectWmStockInstanceById(line.getInstanceId());
        if (instance == null) throw new ServiceException("实物实例不存在：" + line.getInstanceId());
        if (line.getItemId() != null && !line.getItemId().equals(instance.getItemId()))
            throw new ServiceException("实物实例[" + instance.getInstanceCode() + "]与发料物料不符");
        BigDecimal need = toBaseQuantity(line);
        BigDecimal remain = instance.getRemainingQuantity() != null ? instance.getRemainingQuantity() : BigDecimal.ZERO;
        if (remain.compareTo(need) < 0)
            throw new ServiceException("母卷[" + instance.getInstanceCode() + "]剩余 " + remain
                    + "，不足本次发料 " + need);
        line.setInstanceCode(instance.getInstanceCode());
        if (line.getBatchId() == null && instance.getBatchId() != null)
        {
            line.setBatchId(instance.getBatchId());
            line.setBatchCode(instance.getBatchCode());
        }
        if (line.getWarehouseId() == null && instance.getWarehouseId() != null)
        {
            line.setWarehouseId(instance.getWarehouseId());
            line.setWarehouseCode(instance.getWarehouseCode());
            line.setWarehouseName(instance.getWarehouseName());
        }
    }

    /** 以实例实际库存记录覆盖事务的 6 元组，保证扣的就是实例所在桶 */
    private void applyStockContext(WmTransaction tx, WmMaterialStock stock)
    {
        tx.setBatchId(stock.getBatchId());
        tx.setBatchCode(stock.getBatchCode());
        tx.setWarehouseId(stock.getWarehouseId());
        tx.setWarehouseCode(stock.getWarehouseCode());
        tx.setWarehouseName(stock.getWarehouseName());
        tx.setVendorId(stock.getVendorId());
        tx.setLocationId(stock.getLocationId());
        tx.setAreaId(stock.getAreaId());
        tx.setWorkorderId(stock.getWorkorderId());
    }

    /** 分切单发料行校验：物料有在库实例时必须指定母卷，避免按汇总桶发料导致母子追溯断链 */
    private void validateSlittingInstanceBound(String sourceType, List<WmOutsourceIssueLine> lines)
    {
        if (!SOURCE_TYPE_SLITTING.equals(sourceType) || lines == null) return;
        for (WmOutsourceIssueLine line : lines)
        {
            if (line.getInstanceId() != null || line.getItemId() == null) continue;
            WmStockInstance query = new WmStockInstance();
            query.setItemId(line.getItemId());
            List<WmStockInstance> avail = stockInstanceService.selectAvailableInstances(query);
            if (avail != null && !avail.isEmpty())
                throw new ServiceException("分切单发料需指定母卷实物实例：" + line.getItemName()
                        + "（在单据配置的发料明细里选择母卷编号后重试）");
        }
    }

    /** 单母卷分切单：把母卷实例回写单头 sourceRefId（子件 parent_instance_id 取此值） */
    private void bindSlittingSourceInstance(WmOutsourceOrder order, List<WmOutsourceIssueLine> lines)
    {
        if (!SOURCE_TYPE_SLITTING.equals(order.getSourceType())) return;
        List<WmOutsourceIssueLine> bound = new ArrayList<>();
        for (WmOutsourceIssueLine line : lines)
        {
            if (line.getInstanceId() != null) bound.add(line);
        }
        if (bound.size() != 1)
        {
            if (bound.size() > 1)
                log.warn("分切单绑定多个母卷，子件母卷追溯按批次匹配: orderId={}, 母卷数={}",
                        order.getOrderId(), bound.size());
            return;
        }
        Long instanceId = bound.get(0).getInstanceId();
        order.setSourceRefId(instanceId);
        WmOutsourceOrder upd = new WmOutsourceOrder();
        upd.setOrderId(order.getOrderId());
        upd.setSourceRefId(instanceId);
        upd.setUpdateBy(SecurityUtils.getUsername());
        upd.setUpdateTime(DateUtils.getNowDate());
        orderMapper.updateOutsourceOrder(upd);
    }

    private WmTransaction buildPickTx(WmOutsourceIssueLine line, WmOutsourceOrder order)
    {
        WmTransaction tx = new WmTransaction();
        tx.setTransactionType(TransactionTypeEnum.OUTSOURCE_ISSUE.getCode());
        tx.setSourceDocType(SOURCE_DOC_OUTSOURCE);
        tx.setSourceDocId(order.getOrderId());
        tx.setSourceDocCode(order.getOrderCode());
        tx.setSourceLineId(line.getLineId() != null ? line.getLineId() : 0L);
        tx.setItemId(line.getItemId());
        tx.setItemCode(line.getItemCode());
        tx.setItemName(line.getItemName());
        tx.setSpecification(line.getSpecification());
        tx.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        tx.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        tx.setQuantity(line.getQuantity().negate());
        tx.setBatchId(line.getBatchId());
        tx.setBatchCode(line.getBatchCode());
        tx.setWarehouseId(line.getWarehouseId());
        tx.setWarehouseCode(line.getWarehouseCode());
        tx.setWarehouseName(line.getWarehouseName());
        // 外协发料扣的是我方原料库存（workorder_id=0 的通用库存），不设 workorderId——
        // 否则 initStock 会按 workorder_id=工单号匹配库存，找不到原料库存记录（与厂内领料 WmIssueHeaderServiceImpl 一致）。
        // 单据与工单的关联由 sourceDocType=OUTSOURCE/sourceDocId(外协单头) 及 writeIssueTrace 承载。
        tx.setWorkorderId(null);
        tx.setWorkorderCode(null);
        // 发料扣的是我方原料库存：采购收货按 PO 供应商分桶（vendor_id 非 0），
        // 必须按 item+batch+warehouse 定位真实库存桶回填 vendorId，否则 6 元组匹配
        // 会因 vendor_id=0 找不到记录而误报"库存记录不存在"。
        WmMaterialStock pickStock = resolvePickStock(line);
        if (pickStock != null)
        {
            tx.setVendorId(pickStock.getVendorId());
            tx.setLocationId(pickStock.getLocationId());
            tx.setAreaId(pickStock.getAreaId());
        }
        tx.setTransactionTime(new Date());
        return tx;
    }

    /** 构建收货入库事务（OUTSOURCE_RECPT 正数） */
    private WmTransaction buildRecptTx(WmOutsourceRecptLine line, WmOutsourceOrder order)
    {
        WmTransaction tx = new WmTransaction();
        tx.setTransactionType(TransactionTypeEnum.OUTSOURCE_RECPT.getCode());
        tx.setSourceDocType(SOURCE_DOC_OUTSOURCE);
        tx.setSourceDocId(order.getOrderId());
        tx.setSourceDocCode(order.getOrderCode());
        tx.setSourceLineId(line.getLineId() != null ? line.getLineId() : 0L);
        tx.setItemId(line.getItemId());
        tx.setItemCode(line.getItemCode());
        tx.setItemName(line.getItemName());
        tx.setSpecification(line.getSpecification());
        tx.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        tx.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        tx.setQuantity(line.getQuantity());
        tx.setBatchId(line.getBatchId());
        tx.setBatchCode(line.getBatchCode());
        tx.setWarehouseId(line.getWarehouseId());
        tx.setWarehouseCode(line.getWarehouseCode());
        tx.setWarehouseName(line.getWarehouseName());
        // 外协收货入的是我方通用仓库库存（workorder_id=0, vendor_id=0），不设 workorderId/vendorId——
        // 否则会新建工单专属/厂商桶库存记录，与厂内产品入库(WmProductRecpt)及 buildPickTx 口径不一致；
        // 厂内 FIFO 领料(WmIssueHeaderServiceImpl) 只探测 vendor_id=0 的库存，若入到厂商桶将永远选不中。
        // 工单/厂商关联由 sourceDocType/sourceDocId(外协单) + trace 边承载。
        tx.setWorkorderId(null);
        tx.setWorkorderCode(null);
        tx.setTransactionTime(new Date());
        return tx;
    }

    /**
     * 外协收货按实物实例建档：强制逐件/自动单实例物料一条收货行落一件（卷/根/桶），
     * 随后把库存辅助数量刷成在库件数，避免「主数量入库、辅助数量为 0、无实物记录」。
     * 分切单子件实例在录结果时已建（sourceRefType=STOCK_INSTANCE），此处跳过，由分切策略回填库存桶。
     */
    private void createRecptInstances(WmOutsourceOrder order, List<WmOutsourceRecptLine> lines,
                                      Map<Long, WmTransaction> recptTxByLine)
    {
        for (WmOutsourceRecptLine line : lines)
        {
            if (line.getItemId() == null || SOURCE_REF_STOCK_INSTANCE.equals(line.getSourceRefType()))
            {
                continue;
            }
            WmTransaction tx = recptTxByLine.get(line.getLineId());
            if (tx == null || tx.getMaterialStockId() == null)
            {
                continue;
            }
            Long stockId = tx.getMaterialStockId();
            if (INSTANCE_MODE_NONE.equals(resolveInstanceMode(line.getItemId())))
            {
                continue;
            }
            // 该库存桶已有实例（重复收货/历史数据）时只校正辅助数量，不重复建档
            if (stockInstanceService.countActiveByStockId(stockId) > 0)
            {
                transactionService.refreshInstanceAuxQuantity(stockId);
                continue;
            }
            if (line.getQuantity() == null || line.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
            {
                continue;
            }
            WmStockInstance one = new WmStockInstance();
            one.setOriginalQuantity(line.getQuantity());
            stockInstanceService.createInstancesForStock(stockId, buildRecptInstanceTemplate(line, order), List.of(one));
            transactionService.refreshInstanceAuxQuantity(stockId);
        }
    }

    /** 物料级实例模式（0 不建 / 1 强制逐件 / 2 自动单实例），未配置视为 0 */
    private String resolveInstanceMode(Long itemId)
    {
        MdItemBatchConfig config = mdItemBatchConfigService.selectMdItemBatchConfigByItemId(itemId);
        return config == null || StringUtils.isEmpty(config.getInstanceFlag())
                ? INSTANCE_MODE_NONE : config.getInstanceFlag();
    }

    /** 收货实例模板：物料/批次/供应商/仓库/单位从收货行与单头继承 */
    private WmStockInstance buildRecptInstanceTemplate(WmOutsourceRecptLine line, WmOutsourceOrder order)
    {
        WmStockInstance t = new WmStockInstance();
        t.setInstanceType(resolveInstanceType(line.getItemId()));
        t.setItemId(line.getItemId());
        t.setItemCode(line.getItemCode());
        t.setItemName(line.getItemName());
        t.setSpecification(line.getSpecification());
        t.setBatchId(line.getBatchId());
        t.setBatchCode(line.getBatchCode());
        t.setVendorId(order.getVendorId());
        t.setVendorCode(order.getVendorCode());
        t.setVendorName(order.getVendorName());
        t.setQuantityUom(line.getUnitOfMeasure());
        t.setWarehouseId(line.getWarehouseId());
        t.setWarehouseCode(line.getWarehouseCode());
        t.setWarehouseName(line.getWarehouseName());
        return t;
    }

    /** 实例类型取物料辅助单位；物料未配置时退回分类（含父链）默认辅助单位 */
    private String resolveInstanceType(Long itemId)
    {
        MdItem item = mdItemMapper.selectMdItemById(itemId);
        if (item == null)
        {
            return null;
        }
        if (StringUtils.isNotEmpty(item.getUnit2()))
        {
            return item.getUnit2();
        }
        if (item.getItemTypeId() == null || item.getItemTypeId() <= 0)
        {
            return null;
        }
        MdItemType defaults = mdItemTypeService.selectEffUnitDefaults(item.getItemTypeId());
        return defaults == null ? null : defaults.getDefaultUnit2();
    }

    /**
     * 发料追溯：写两条边
     *   1. MATERIAL_STOCK → OUTSOURCE_ORDER：外协单维度锚点，承载供应商/工序详情
     *   2. MATERIAL_STOCK → CARD：与厂内 ISSUE 边对称，让反查追溯从 CARD 能回溯到原料库存
     * child 用外协单而非供应商，避免同一供应商的全部历史外协单在追溯图上汇聚成扇出枢纽；
     * 供应商信息保留在 trace.vendor_id 和外协单节点描述上。
     */
    private void writeIssueTrace(WmOutsourceIssueLine line, WmOutsourceOrder order, Long materialStockId)
    {
        Long parentStockId = materialStockId != null ? materialStockId
                : (line.getSourceRefId() != null ? line.getSourceRefId() : 0L);
        boolean byInstance = line.getInstanceId() != null;
        ProMaterialTrace trace = new ProMaterialTrace();
        trace.setTraceType("OUTSOURCE_ISSUE");
        // 绑了母卷实例时以实例为父节点（与厂内领料一致），子件可据此反查具体母卷
        trace.setParentType(byInstance ? "STOCK_INSTANCE" : "MATERIAL_STOCK");
        // 使用实际扣减的库存记录 ID（processTransaction 返回），避免 parentId=0 断链
        trace.setParentId(byInstance ? line.getInstanceId() : parentStockId);
        trace.setChildType("OUTSOURCE_ORDER");
        trace.setChildId(order.getOrderId());
        trace.setQuantity(line.getQuantity());
        trace.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        trace.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        trace.setVendorId(order.getVendorId());
        trace.setWorkorderId(order.getWorkorderId());
        trace.setCardId(order.getCardId());
        trace.setProcessId(order.getProcessId());
        trace.setTraceTime(DateUtils.getNowDate());
        trace.setCreateTime(DateUtils.getNowDate());
        trace.setCreateBy(SecurityUtils.getUsername());
        traceMapper.insertProMaterialTrace(trace);

        // 补 MATERIAL_STOCK → CARD 边，与厂内发料 ISSUE 边对称，修复反查追溯在 CARD 节点断联
        if (order.getCardId() != null)
        {
            ProMaterialTrace cardEdge = new ProMaterialTrace();
            cardEdge.setTraceType("OUTSOURCE_ISSUE");
            cardEdge.setParentType(byInstance ? "STOCK_INSTANCE" : "MATERIAL_STOCK");
            cardEdge.setParentId(byInstance ? line.getInstanceId() : parentStockId);
            cardEdge.setChildType("CARD");
            cardEdge.setChildId(order.getCardId());
            cardEdge.setQuantity(line.getQuantity());
            cardEdge.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
            cardEdge.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
            cardEdge.setVendorId(order.getVendorId());
            cardEdge.setWorkorderId(order.getWorkorderId());
            cardEdge.setCardId(order.getCardId());
            cardEdge.setProcessId(order.getProcessId());
            cardEdge.setTraceTime(DateUtils.getNowDate());
            cardEdge.setCreateTime(DateUtils.getNowDate());
            cardEdge.setCreateBy(SecurityUtils.getUsername());
            traceMapper.insertProMaterialTrace(cardEdge);
        }
    }

    /**
     * 收货追溯：OUTSOURCE_ORDER → FEEDBACK。
     * parent 用外协单而非供应商，与发料边对称，外协单作为追溯作用域锚点。
     */
    private void writeRecptTrace(WmOutsourceRecptLine line, WmOutsourceOrder order, Long feedbackId)
    {
        ProMaterialTrace trace = new ProMaterialTrace();
        trace.setTraceType("OUTSOURCE_RECPT");
        trace.setParentType("OUTSOURCE_ORDER");
        trace.setParentId(order.getOrderId());
        trace.setChildType("FEEDBACK");
        trace.setChildId(feedbackId);
        trace.setQuantity(line.getQuantity());
        trace.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        trace.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        trace.setVendorId(order.getVendorId());
        trace.setWorkorderId(order.getWorkorderId());
        trace.setCardId(order.getCardId());
        trace.setProcessId(order.getProcessId());
        trace.setFeedbackId(feedbackId);
        trace.setTraceTime(DateUtils.getNowDate());
        trace.setCreateTime(DateUtils.getNowDate());
        trace.setCreateBy(SecurityUtils.getUsername());
        traceMapper.insertProMaterialTrace(trace);
    }

    /**
     * 入库追溯：FEEDBACK → MATERIAL_STOCK（外协成品入库）。
     * 与厂内产出入库 WmProductRecptServiceImpl.writeProduceStockinTrace 对等，
     * 补齐收货后到库存的边，避免入库库存成为追溯孤儿。
     */
    private void writeStockinTrace(WmOutsourceRecptLine line, WmOutsourceOrder order,
                                   Long feedbackId, WmTransaction recptTx)
    {
        ProMaterialTrace trace = new ProMaterialTrace();
        trace.setTraceType("OUTSOURCE_RECPT");
        trace.setParentType("FEEDBACK");
        trace.setParentId(feedbackId);
        trace.setChildType("MATERIAL_STOCK");
        trace.setChildId(recptTx.getMaterialStockId());
        trace.setQuantity(line.getQuantity());
        trace.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
        trace.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
        trace.setVendorId(order.getVendorId());
        trace.setWorkorderId(order.getWorkorderId());
        trace.setCardId(order.getCardId());
        trace.setProcessId(order.getProcessId());
        trace.setFeedbackId(feedbackId);
        trace.setTransactionId(recptTx.getTransactionId());
        trace.setTraceTime(DateUtils.getNowDate());
        trace.setCreateTime(DateUtils.getNowDate());
        trace.setCreateBy(SecurityUtils.getUsername());
        traceMapper.insertProMaterialTrace(trace);
    }

    /**
     * 分切物料转换追溯：MATERIAL_STOCK(母卷/原料) ─SLIT→ MATERIAL_STOCK(子卷/成品)。
     * <p>一卷原料纸发出去分切，回厂时变成多个不同规格的子卷入库（1→N 物料转换）。
     * 输入库存从本单 OUTSOURCE_ISSUE 边取（发料时扣减的母卷库存），
     * 输出库存从收货事务的 materialStockId 取。
     * <p>仅 SLITTING 来源类型调用；用 NOT EXISTS 防重复。
     */
    private void writeSlitTransformTraces(WmOutsourceOrder order, Long feedbackId,
                                          List<WmOutsourceRecptLine> recptLines,
                                          Map<Long, WmTransaction> recptTxByLine)
    {
        // 收集输入库存：本单 OUTSOURCE_ISSUE 边的 parent MATERIAL_STOCK
        List<ProMaterialTrace> issueTraces = traceMapper.selectByChild("OUTSOURCE_ORDER", order.getOrderId());
        Set<Long> inputStockIds = new java.util.LinkedHashSet<>();
        if (issueTraces != null)
        {
            for (ProMaterialTrace t : issueTraces)
            {
                if ("OUTSOURCE_ISSUE".equals(t.getTraceType())
                        && "MATERIAL_STOCK".equals(t.getParentType())
                        && t.getParentId() != null && t.getParentId() > 0)
                {
                    inputStockIds.add(t.getParentId());
                }
            }
        }
        if (inputStockIds.isEmpty()) return;

        String operator = SecurityUtils.getUsername();
        for (WmOutsourceRecptLine line : recptLines)
        {
            WmTransaction recptTx = recptTxByLine.get(line.getLineId());
            if (recptTx == null || recptTx.getMaterialStockId() == null) continue;
            Long outputStockId = recptTx.getMaterialStockId();
            for (Long inputStockId : inputStockIds)
            {
                if (inputStockId.equals(outputStockId)) continue;
                ProMaterialTrace trace = new ProMaterialTrace();
                trace.setTraceType("SLIT");
                trace.setParentType("MATERIAL_STOCK");
                trace.setParentId(inputStockId);
                trace.setChildType("MATERIAL_STOCK");
                trace.setChildId(outputStockId);
                trace.setQuantity(line.getQuantity());
                trace.setUnitOfMeasure(line.getUnitOfMeasure() != null ? line.getUnitOfMeasure() : "TON");
                trace.setUnitName(line.getUnitName() != null ? line.getUnitName() : "吨");
                trace.setVendorId(order.getVendorId());
                trace.setWorkorderId(order.getWorkorderId());
                trace.setCardId(order.getCardId());
                trace.setProcessId(order.getProcessId());
                trace.setFeedbackId(feedbackId);
                trace.setTraceTime(DateUtils.getNowDate());
                trace.setCreateTime(DateUtils.getNowDate());
                trace.setCreateBy(operator);
                traceMapper.insertProMaterialTrace(trace);
            }
        }
    }

    /**
     * 外协加工追溯：CARD/WORKORDER → FEEDBACK。
     * 外协报工 createFeedback 直接走 mapper（绕过 ProFeedbackServiceImpl.insertProFeedback，
     * 避免触发 BOM 自动填充和工序序校验），故在此补齐 CARD→FEEDBACK 边，
     * 让外协报工挂回生产主链。无 cardId 时退化到 WORKORDER，两者皆无则跳过。
     */
    private void writeCardFeedbackTrace(WmOutsourceOrder order, Long feedbackId)
    {
        String parentType;
        Long parentId;
        if (order.getCardId() != null)
        {
            parentType = "CARD";
            parentId = order.getCardId();
        }
        else if (order.getWorkorderId() != null)
        {
            parentType = "WORKORDER";
            parentId = order.getWorkorderId();
        }
        else
        {
            return;
        }
        ProMaterialTrace trace = new ProMaterialTrace();
        trace.setTraceType("OUTSOURCE_PROCESS");
        trace.setParentType(parentType);
        trace.setParentId(parentId);
        trace.setChildType("FEEDBACK");
        trace.setChildId(feedbackId);
        // 数量取报工聚合数量（createFeedback 已按收货行汇总），这里查一次
        ProFeedback fb = feedbackMapper.selectProFeedbackByRecordId(feedbackId);
        trace.setQuantity(fb != null && fb.getQuantity() != null ? fb.getQuantity() : BigDecimal.ZERO);
        trace.setUnitOfMeasure(fb != null && fb.getUnitOfMeasure() != null ? fb.getUnitOfMeasure() : "TON");
        trace.setUnitName(fb != null && fb.getUnitName() != null ? fb.getUnitName() : "吨");
        trace.setVendorId(order.getVendorId());
        trace.setWorkorderId(order.getWorkorderId());
        trace.setCardId(order.getCardId());
        trace.setProcessId(order.getProcessId());
        trace.setFeedbackId(feedbackId);
        trace.setTraceTime(DateUtils.getNowDate());
        trace.setCreateTime(DateUtils.getNowDate());
        trace.setCreateBy(SecurityUtils.getUsername());
        traceMapper.insertProMaterialTrace(trace);
    }

    /**
     * 流转卡 → OUTSOURCING（发料时卡可能未建，先查存在再更新）。
     * 仅 ACTIVE → OUTSOURCING：不回退 COMPLETED/CANCELLED 卡，也防止同卡不同工序并发外协单覆盖 currentProcessId。
     * 卡已 OUTSOURCING（幂等重发）返回 0 视为正常跳过。
     */
    private void markCardOutsourcing(WmOutsourceOrder order)
    {
        if (order.getCardId() == null) return;
        ProCard existing = cardMapper.selectProCardByCardId(order.getCardId());
        if (existing == null)
        {
            log.debug("流转卡尚未建立，跳过外协标记: cardId={}", order.getCardId());
            return;
        }
        int rows = cardMapper.markOutsourcingIfActive(
                order.getCardId(), order.getProcessId(), order.getProcessName(),
                SecurityUtils.getUsername());
        if (rows == 0)
            log.debug("流转卡非 ACTIVE 状态，跳过外协标记（不回退已完工/已外协卡）: cardId={}, status={}",
                    order.getCardId(), existing.getStatus());
    }

    /**
     * 外协单缺卡关联时按工单回补：建单早于开工建卡的时序下 order.cardId 为空，
     * 发料标记（markCardOutsourcing）与收货推进（advanceCard）都会因空关联被跳过。
     * 仅回补 ACTIVE 卡——不碰其它外协单已占用（OUTSOURCING）或已完结的卡；
     * 工单无 ACTIVE 卡（未开工/全部外占）保持为空，由推进逻辑自行跳过。包内可见以便单测。
     */
    void resolveOrderCardIfAbsent(WmOutsourceOrder order)
    {
        if (order.getCardId() != null || order.getWorkorderId() == null) return;
        ProCard q = new ProCard();
        q.setWorkorderId(order.getWorkorderId());
        List<ProCard> cards = cardMapper.selectProCardList(q);
        ProCard picked = (cards == null) ? null : cards.stream()
                .filter(c -> STATUS_CARD_ACTIVE.equals(c.getStatus()))
                .findFirst().orElse(null);
        if (picked == null)
        {
            log.debug("外协单缺卡关联且工单无 ACTIVE 卡，跳过回补: orderId={}, workorderId={}",
                    order.getOrderId(), order.getWorkorderId());
            return;
        }
        order.setCardId(picked.getCardId());
        log.info("外协单回补卡关联: orderId={}, workorderId={}, cardId={}",
                order.getOrderId(), order.getWorkorderId(), picked.getCardId());
    }

    /**
     * 流转卡恢复 ACTIVE 或推进（只前进不回退，防止乱序收货导致卡工序倒退）。
     * 使用条件 UPDATE（仅 OUTSOURCING → 目标状态）防止并发收货丢失更新；返回 0 视为幂等已推进。
     */
    private void advanceCard(WmOutsourceOrder order, Long feedbackId, String operator)
    {
        ProFeedback fb = feedbackMapper.selectProFeedbackByRecordId(feedbackId);
        if (fb == null) return;
        Long forwardProcessId = resolveForwardProcessId(order);
        String forwardProcessName = forwardProcessId != null ? order.getProcessName() : null;

        String targetStatus = STATUS_CARD_ACTIVE;
        if (isLastProcess(order))
        {
            ProCard card = cardMapper.selectProCardByCardId(order.getCardId());
            if (card != null)
            {
                BigDecimal produced = nvl(feedbackMapper.sumAuditedQualifiedByCardAndProcess(
                        order.getCardId(), order.getProcessId()));
                BigDecimal planned = nvl(card.getQuantityTransfered());
                if (produced.compareTo(planned) >= 0) targetStatus = STATUS_CARD_COMPLETED;
            }
        }
        int rows = cardMapper.advanceCard(
                order.getCardId(), forwardProcessId, forwardProcessName, targetStatus,
                STATUS_CARD_OUTSOURCING, operator);
        if (rows == 0)
            log.debug("流转卡推进跳过（已推进或状态不符）: cardId={}, target={}", order.getCardId(), targetStatus);
    }

    /**
     * 判断外协工序是否在卡当前工序之后：只前进不回退。
     * 串行路线（SS）：reportPos > currentPos 时返回 processId；否则返回 null（跳过覆写）。
     * 并行路线（FS）或无位置信息时保守返回 processId（允许推进）。
     */
    private Long resolveForwardProcessId(WmOutsourceOrder order)
    {
        if (order.getRouteId() == null || order.getProcessId() == null) return order.getProcessId();
        List<ProRouteProcess> routeProcesses = routeProcessMapper.selectProRouteProcessByRouteId(order.getRouteId());
        if (routeProcesses == null || routeProcesses.isEmpty()) return order.getProcessId();
        Map<Long, Integer> posByProcess = new HashMap<>();
        for (int i = 0; i < routeProcesses.size(); i++)
        {
            ProRouteProcess rp = routeProcesses.get(i);
            if (rp.getProcessId() != null) posByProcess.put(rp.getProcessId(), rp.getOrderNum() != null ? rp.getOrderNum() : i);
        }
        Integer reportPos = posByProcess.get(order.getProcessId());
        if (reportPos == null) return order.getProcessId();
        ProCard card = cardMapper.selectProCardByCardId(order.getCardId());
        if (card == null || card.getCurrentProcessId() == null) return order.getProcessId();
        Integer currentPos = posByProcess.get(card.getCurrentProcessId());
        if (currentPos == null) return order.getProcessId();
        // 只在新工序位置更靠后时才推进
        return reportPos > currentPos ? order.getProcessId() : null;
    }

    private boolean isLastProcess(WmOutsourceOrder order)
    {
        if (order.getRouteId() == null || order.getProcessId() == null) return false;
        ProRouteProcess last = routeProcessMapper.selectLastProcessByRouteId(order.getRouteId());
        return last != null && last.getProcessId().equals(order.getProcessId());
    }

    /** 建轻量报工（status=AUDITED，只插主表） */
    private Long createFeedback(WmOutsourceOrder order, List<WmOutsourceRecptLine> lines, String operator)
    {
        if (lines == null || lines.isEmpty())
            throw new ServiceException("收货行为空，无法建报工");
        // 报工物料取收货行（成品），不再固定取首个发料行（原料），避免多物料/分切母子卷混淆
        WmOutsourceRecptLine firstRecpt = lines.get(0);
        ProFeedback fb = new ProFeedback();
        fb.setFeedbackType(FEEDBACK_SOURCE_OUTSOURCE);
        fb.setFeedbackCode(autoCodeGenerator.genSerialCode("FEEDBACK_CODE", null));
        fb.setWorkorderId(order.getWorkorderId() != null ? order.getWorkorderId() : PLACEHOLDER_WORKORDER_ID);
        fb.setWorkorderCode(order.getWorkorderCode());
        // 报工记录补齐工单名称与任务关联（外协单头历史上未冗余名称，报工列表需要展示）
        fillFeedbackWorkorderContext(fb, order);
        fb.setProcessId(order.getProcessId() != null ? order.getProcessId() : PLACEHOLDER_WORKORDER_ID);
        fb.setProcessCode(order.getProcessCode());
        fb.setProcessName(order.getProcessName());
        fb.setCardId(order.getCardId());
        fb.setRouteId(order.getRouteId() != null ? order.getRouteId() : PLACEHOLDER_WORKORDER_ID);
        fb.setWorkstationId(ProConstants.WS_VIRTUAL_ID);
        fb.setItemId(firstRecpt.getItemId());
        fb.setItemCode(firstRecpt.getItemCode());
        fb.setItemName(firstRecpt.getItemName());
        fb.setUnitOfMeasure(firstRecpt.getUnitOfMeasure() != null ? firstRecpt.getUnitOfMeasure() : "TON");
        fb.setUnitName(firstRecpt.getUnitName() != null ? firstRecpt.getUnitName() : "吨");
        BigDecimal qty = lines.stream().map(l -> nvl(l.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
        fb.setQuantity(qty);
        fb.setQuantityFeedback(qty);
        fb.setQuantityQualified(qty);
        fb.setQuantityUnqualified(BigDecimal.ZERO);
        fb.setQuantityUncheck(BigDecimal.ZERO);
        fb.setQuantityLaborScrap(BigDecimal.ZERO);
        fb.setQuantityMaterialScrap(BigDecimal.ZERO);
        fb.setQuantityOtherScrap(BigDecimal.ZERO);
        fb.setUserName(operator);
        fb.setFeedbackChannel(FEEDBACK_CLIENT_PC);
        fb.setFeedbackTime(DateUtils.getNowDate());
        fb.setStatus(FEEDBACK_STATUS_AUDITED);
        // 外协关联：反馈反查外协发料单及厂商（本框架无独立收货单头，收货即订单转 RECEIVED）
        fb.setOutsourceIssueId(order.getOrderId());
        fb.setOutsourceIssueCode(order.getOrderCode());
        fb.setVendorId(order.getVendorId());
        fb.setVendorCode(order.getVendorCode());
        fb.setVendorName(order.getVendorName());
        // 多工厂外协：冗余外协厂工厂ID，与外协 8 表约定一致（M7 接线，否则跨厂报工数据隔离断链）
        fb.setOutsourceFactoryId(order.getOutsourceFactoryId());
        fb.setCreateTime(DateUtils.getNowDate());
        fb.setCreateBy(operator);
        feedbackMapper.insertProFeedback(fb);

        // 末工序回写工单产量 + 自动完工（与 ProFeedbackServiceImpl.auditFeedback 一致）
        if (order.getWorkorderId() != null && isLastProcess(order))
        {
            workorderMapper.addQuantityProduced(order.getWorkorderId(), qty);
            workorderDocService.autoCompleteWorkorderIfQualified(order.getWorkorderId());
        }
        return fb.getRecordId();
    }

    /** 报工记录补齐工单名称与工序任务（外协单头未冗余名称时回查工单主数据） */
    private void fillFeedbackWorkorderContext(ProFeedback fb, WmOutsourceOrder order)
    {
        if (order.getWorkorderId() == null) return;
        ProWorkorder wo = workorderMapper.selectProWorkorderByWorkorderId(order.getWorkorderId());
        if (wo != null)
        {
            fb.setWorkorderName(wo.getWorkorderName());
            if (fb.getWorkorderCode() == null) fb.setWorkorderCode(wo.getWorkorderCode());
        }
        if (order.getProcessId() == null) return;
        ProTask query = new ProTask();
        query.setWorkorderId(order.getWorkorderId());
        query.setProcessId(order.getProcessId());
        List<ProTask> tasks = proTaskMapper.selectProTaskList(query);
        if (tasks == null || tasks.isEmpty()) return;
        // 优先关联生产中任务；同一工序若有多个批次任务，已完成的历史任务也可关联（排除已取消）
        ProTask task = tasks.stream()
                .filter(t -> ProConstants.TASK_STATUS_PRODUCING.equals(t.getStatus()))
                .findFirst()
                .orElseGet(() -> tasks.stream()
                        .filter(t -> !ProConstants.TASK_STATUS_CANCEL.equals(t.getStatus()))
                        .findFirst().orElse(tasks.get(0)));
        fb.setTaskId(task.getTaskId());
        fb.setTaskCode(task.getTaskCode());
    }

    /** 加载完整订单（头 + 发料行 + 收货行），写操作后返回给前端避免数据缺失 */
    private WmOutsourceOrder loadFullOrder(Long orderId)
    {
        WmOutsourceOrder order = orderMapper.selectOutsourceOrderByOrderId(orderId);
        if (order != null)
        {
            order.setIssueLines(lineMapper.selectIssueLinesByOrderId(orderId));
            order.setRecptLines(lineMapper.selectRecptLinesByOrderId(orderId));
            order.setProcessLines(processLineMapper.selectByOrderId(orderId));
        }
        return order;
    }

    /**
     * 外协收货后推进任务状态：按 workorderId+processId 找任务，累加已生产量，产够则置 COMPLETED。
     * 异常向上抛出以回滚收货事务。
     */
    private void advanceTask(WmOutsourceOrder order, List<WmOutsourceRecptLine> recptLines, String operator)
    {
        if (order.getWorkorderId() == null || order.getProcessId() == null) return;
        ProTask query = new ProTask();
        query.setWorkorderId(order.getWorkorderId());
        query.setProcessId(order.getProcessId());
        List<ProTask> tasks = proTaskMapper.selectProTaskList(query);
        if (tasks == null || tasks.isEmpty()) return;
        // 外协任务可能仍为 NORMAL/PREPARE（未下发就外发），只跳过终态(CANCEL/COMPLETED)
        ProTask target = tasks.stream()
                .filter(t -> !ProConstants.TASK_STATUS_CANCEL.equals(t.getStatus())
                        && !ProConstants.TASK_STATUS_COMPLETED.equals(t.getStatus()))
                .findFirst().orElse(null);
        if (target == null)
        {
            log.warn("外协收货未找到可推进任务: workorderId={}, processId={}", order.getWorkorderId(), order.getProcessId());
            return;
        }
        BigDecimal totalQty = recptLines.stream()
                .map(l -> nvl(l.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
        proTaskMapper.addQuantityProduced(target.getTaskId(), totalQty, totalQty, BigDecimal.ZERO);
        // 外协收货即整道工序交付完成：直接置 COMPLETED，并按计划量补齐已生产量。
        // 外协产出单位（吨/卷）与任务计划单位（个）可能不同，不能按数量比较判断完成。
        int rows = proTaskMapper.completeTaskFromOutsource(target.getTaskId(), operator);
        if (rows > 0)
            log.info("外协收货推进任务完成: taskId={}, 收货量={}", target.getTaskId(), totalQty);
    }

    /**
     * 多工序收货：逐工序行推进对应任务（完成/补齐产量），并回写工序行完成数量。
     * 无工序行的旧单回退到 {@link #advanceTask}。
     */
    private void advanceProcessTasks(WmOutsourceOrder order, List<WmOutsourceRecptLine> recptLines, String operator)
    {
        List<WmOutsourceProcessLine> processLines = processLineMapper.selectByOrderId(order.getOrderId());
        if (processLines == null || processLines.isEmpty())
        {
            advanceTask(order, recptLines, operator);
            return;
        }
        if (order.getWorkorderId() == null) return;
        BigDecimal totalQty = recptLines.stream()
                .map(l -> nvl(l.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
        Set<Long> doneTaskIds = new HashSet<>();
        for (WmOutsourceProcessLine line : processLines)
        {
            if (line.getProcessId() == null) continue;
            ProTask target = resolveProcessLineTask(order.getWorkorderId(), line);
            if (target == null || !doneTaskIds.add(target.getTaskId())) continue;
            if (ProConstants.TASK_STATUS_CANCEL.equals(target.getStatus())
                    || ProConstants.TASK_STATUS_COMPLETED.equals(target.getStatus())) continue;
            proTaskMapper.completeTaskFromOutsource(target.getTaskId(), operator);
            // 按工序录入的完成数量优先保留；未按工序录入时回退为计划量
            BigDecimal doneQty = nvl(line.getDoneQty()).compareTo(BigDecimal.ZERO) > 0
                    ? line.getDoneQty()
                    : (line.getPlanQty() != null ? line.getPlanQty() : totalQty);
            processLineMapper.updateDoneQty(order.getOrderId(), line.getLineId(), doneQty);
            log.info("多工序收货推进任务完成: orderId={}, processId={}, taskId={}",
                    order.getOrderId(), line.getProcessId(), target.getTaskId());
        }
    }

    /** 工序行对应任务：优先行上 taskId，其次按工单+工序回查（优先生产中/非终态） */
    private ProTask resolveProcessLineTask(Long workorderId, WmOutsourceProcessLine line)
    {
        if (line.getTaskId() != null)
        {
            ProTask task = proTaskMapper.selectProTaskByTaskId(line.getTaskId());
            if (task != null) return task;
        }
        return findProcessTask(workorderId, line.getProcessId());
    }

    /**
     * 多工序单头工序上下文对齐到路线最靠后工序：
     * 报工/流转卡/末工序判定均基于单头 processId，加工终点才是本单的交付工序。
     */
    private void applyLastProcessContext(WmOutsourceOrder order)
    {
        List<WmOutsourceProcessLine> lines = processLineMapper.selectByOrderId(order.getOrderId());
        if (lines == null || lines.isEmpty()) return;
        WmOutsourceProcessLine last = pickLastProcessLine(order.getRouteId(), lines);
        if (last == null || last.getProcessId() == null) return;
        order.setProcessId(last.getProcessId());
        order.setProcessCode(last.getProcessCode());
        order.setProcessName(last.getProcessName());
    }

    /** 按路线顺序取最靠后的工序行；无路线顺序时取最后一行 */
    private WmOutsourceProcessLine pickLastProcessLine(Long routeId, List<WmOutsourceProcessLine> lines)
    {
        if (routeId != null)
        {
            List<ProRouteProcess> routeProcesses = routeProcessMapper.selectProRouteProcessByRouteId(routeId);
            if (routeProcesses != null && !routeProcesses.isEmpty())
            {
                Map<Long, Integer> posByProcess = new HashMap<>();
                for (int i = 0; i < routeProcesses.size(); i++)
                {
                    ProRouteProcess rp = routeProcesses.get(i);
                    if (rp.getProcessId() != null)
                        posByProcess.put(rp.getProcessId(), rp.getOrderNum() != null ? rp.getOrderNum() : i);
                }
                return lines.stream()
                        .max(Comparator.comparingInt(l -> posByProcess.getOrDefault(l.getProcessId(), -1)))
                        .orElse(lines.get(lines.size() - 1));
            }
        }
        return lines.get(lines.size() - 1);
    }

    /** 收货时补填 cardId（发料时卡可能未建，收货时应已存在） */
    private void ensureCardId(WmOutsourceOrder order)
    {
        if (order.getCardId() != null || order.getWorkorderId() == null) return;
        Long cardId = resolveActiveCardId(order.getWorkorderId());
        if (cardId == null) return;
        order.setCardId(cardId);
        WmOutsourceOrder fix = new WmOutsourceOrder();
        fix.setOrderId(order.getOrderId());
        fix.setCardId(cardId);
        orderMapper.updateOutsourceOrder(fix);
        // 同步回填已有发料追溯边的 card_id，并补插 MATERIAL_STOCK→CARD 边
        backfillIssueTraceCardId(order, cardId);
    }

    /**
     * 回填外协发料追溯边的 card_id，并补插缺失的 MATERIAL_STOCK→CARD 边。
     * 用于草稿在开工前生成（cardId 为空）、执行时卡已建好但 trace 已写入的场景。
     */
    private void backfillIssueTraceCardId(WmOutsourceOrder order, Long cardId)
    {
        List<ProMaterialTrace> issueTraces = traceMapper.selectByChild("OUTSOURCE_ORDER", order.getOrderId());
        if (issueTraces == null) return;
        for (ProMaterialTrace t : issueTraces)
        {
            if (!"OUTSOURCE_ISSUE".equals(t.getTraceType())) continue;
            if (t.getCardId() == null)
            {
                ProMaterialTrace upd = new ProMaterialTrace();
                upd.setTraceId(t.getTraceId());
                upd.setCardId(cardId);
                traceMapper.updateProMaterialTrace(upd);
            }
            Long stockId = t.getParentId();
            if (stockId == null || stockId == 0L) continue;
            boolean exists = issueTraces.stream().anyMatch(x ->
                    "CARD".equals(x.getChildType()) && cardId.equals(x.getChildId())
                    && stockId.equals(x.getParentId())
                    && "OUTSOURCE_ISSUE".equals(x.getTraceType()));
            if (exists) continue;
            ProMaterialTrace cardEdge = new ProMaterialTrace();
            cardEdge.setTraceType("OUTSOURCE_ISSUE");
            cardEdge.setParentType("MATERIAL_STOCK");
            cardEdge.setParentId(stockId);
            cardEdge.setChildType("CARD");
            cardEdge.setChildId(cardId);
            cardEdge.setQuantity(t.getQuantity());
            cardEdge.setUnitOfMeasure(t.getUnitOfMeasure());
            cardEdge.setVendorId(order.getVendorId());
            cardEdge.setWorkorderId(order.getWorkorderId());
            cardEdge.setCardId(cardId);
            cardEdge.setProcessId(order.getProcessId());
            cardEdge.setTraceTime(t.getTraceTime() != null ? t.getTraceTime() : DateUtils.getNowDate());
            cardEdge.setCreateBy("system-cardId-backfill");
            cardEdge.setCreateTime(DateUtils.getNowDate());
            traceMapper.insertProMaterialTrace(cardEdge);
        }
    }

    /** 按工单 ID 查活跃流转卡（ACTIVE/OUTSOURCING），返回最新一张卡 ID；无卡返回 null（工单级生产属正常） */
    private Long resolveActiveCardId(Long workorderId)
    {
        if (workorderId == null) return null;
        ProCard query = new ProCard();
        query.setWorkorderId(workorderId);
        List<ProCard> cards = cardMapper.selectProCardList(query);
        if (cards == null) return null;
        return cards.stream()
                .filter(c -> STATUS_CARD_ACTIVE.equals(c.getStatus())
                        || STATUS_CARD_OUTSOURCING.equals(c.getStatus()))
                .map(ProCard::getCardId)
                .findFirst().orElse(null);
    }

    private static BigDecimal nvl(BigDecimal v) { return v != null ? v : BigDecimal.ZERO; }
}
