package com.ruoyi.system.service.mes.sal.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import com.ruoyi.common.core.domain.entity.SysDictData;
import com.ruoyi.common.core.redis.RedisLockTemplate;
import com.ruoyi.common.enums.SalOrderStatus;
import com.ruoyi.common.enums.SalOrderType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.DictUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdClient;
import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.domain.mes.pro.ProRoute;
import com.ruoyi.system.domain.mes.pro.ProRouteProcess;
import com.ruoyi.system.domain.mes.pro.ProRouteProduct;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.ProWorkorderBom;
import com.ruoyi.system.domain.mes.pro.dto.RouteResolveResult;
import com.ruoyi.system.domain.mes.sal.CrmOrderCreateRequest;
import com.ruoyi.system.domain.mes.sal.CrmOrderLineDTO;
import com.ruoyi.system.domain.mes.sal.SalConstants;
import com.ruoyi.system.domain.mes.sal.SalOrder;
import com.ruoyi.system.domain.mes.sal.SalOrderCreateRequest;
import com.ruoyi.system.domain.mes.sal.SalOrderLine;
import com.ruoyi.system.domain.mes.sal.SalOrderToWorkorderRequest;
import com.ruoyi.system.domain.mes.sal.dto.ErpOrderCancelRequest;
import com.ruoyi.system.domain.mes.sal.dto.ErpOrderLineRequest;
import com.ruoyi.system.domain.mes.sal.dto.ErpOrderReceiveRequest;
import com.ruoyi.system.domain.mes.sal.dto.SalOrderAcceptRequest;
import com.ruoyi.system.domain.mes.sal.vo.SalOrderProgressRow;
import com.ruoyi.system.domain.mes.sal.vo.SalOrderWorkorderCountRow;
import com.ruoyi.system.mapper.mes.md.MdClientMapper;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.mapper.mes.md.MdItemTypeMapper;
import com.ruoyi.system.mapper.mes.pro.ProRouteMapper;
import com.ruoyi.system.mapper.mes.pro.ProRouteProcessMapper;
import com.ruoyi.system.mapper.mes.pro.ProRouteProductMapper;
import com.ruoyi.system.mapper.mes.sal.SalOrderLineMapper;
import com.ruoyi.system.mapper.mes.sal.SalOrderMapper;
import com.ruoyi.system.mapper.mes.sys.SysExternalMappingMapper;
import com.ruoyi.system.service.mes.pro.IProWorkorderService;
import com.ruoyi.system.service.mes.pro.ProRouteResolveService;
import com.ruoyi.system.service.mes.sal.ISalOrderService;
import com.ruoyi.system.service.mes.sys.ISysSyncTaskService;
import com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator;
import com.ruoyi.system.service.mes.sys.integration.ErpCallbackPaths;
import com.ruoyi.system.service.mes.sys.integration.ErpCallbackPayload;

/**
 * 销售订单Service实现
 *
 * 转工单遵循"先锁后事务":Redisson 锁 lineId -> TransactionTemplate 显式开 TX ->
 * 校验可转量 -> 构建 ProWorkorder(回填+来源) -> createWorkorderWithBom。
 * 已转量/可转量查询时按 sales_order_line_id 聚合 qxx_pro_workorder,不存计数列,
 * 取消工单靠状态过滤自动排除,无需回滚。
 *
 * @author qixiaoxia
 * @date 2026-07-15
 */
@Service
public class SalOrderServiceImpl implements ISalOrderService
{
    private static final Logger log = LoggerFactory.getLogger(SalOrderServiceImpl.class);

    @Autowired
    private SalOrderMapper salOrderMapper;

    @Autowired
    private SalOrderLineMapper salOrderLineMapper;

    @Autowired
    private MdItemMapper mdItemMapper;

    @Autowired
    private MdItemTypeMapper mdItemTypeMapper;

    @Autowired
    private MdClientMapper mdClientMapper;

    @Autowired
    private SysExternalMappingMapper externalMappingMapper;

    @Autowired
    private com.ruoyi.system.service.mes.sys.SysExternalDocService externalDocService;

    @Autowired
    private ISysSyncTaskService syncTaskService;

    @Autowired
    private AutoCodeGenerator autoCodeGenerator;

    @Autowired
    private IProWorkorderService proWorkorderService;

    @Autowired
    private ProRouteResolveService proRouteResolveService;

    @Autowired
    private ProRouteProductMapper proRouteProductMapper;

    @Autowired
    private ProRouteMapper proRouteMapper;

    @Autowired
    private ProRouteProcessMapper proRouteProcessMapper;

    @Autowired
    private com.ruoyi.system.service.mes.pro.IProFollowService proFollowService;

    @Autowired
    private RedisLockTemplate lockTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate txTemplate;

    private static final String LOCK_PREFIX = "sal:order:line:toWorkorder:";
    private static final String YES = "Y";
    private static final String NO = "N";
    /** 销售订单接单自动建档物料的默认分类：纸袋成品 */
    private static final String DEFAULT_ITEM_TYPE_CODE = "FINISHED-BAG";
    private static final String DEFAULT_ITEM_TYPE_NAME = "纸袋成品";
    /** qxx_pro_route_process.is_outsource 外发节点取值为 1/0（与订单 Y/N 标志不同源） */
    private static final String OUTSOURCE_NODE = "1";

    @PostConstruct
    void initTx()
    {
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.txTemplate.setTimeout(30);
    }

    @Override
    public SalOrder selectSalOrderByOrderId(Long orderId)
    {
        return salOrderMapper.selectSalOrderByOrderId(orderId);
    }

    @Override
    public List<SalOrder> selectSalOrderList(SalOrder salOrder)
    {
        return salOrderMapper.selectSalOrderList(salOrder);
    }

    @Override
    public List<SalOrder> selectAllConvertible()
    {
        return salOrderMapper.selectSalOrderAllConvertible();
    }

    @Override
    public boolean checkOrderCodeUnique(SalOrder salOrder)
    {
        Long orderId = salOrder.getOrderId();
        SalOrder info = salOrderMapper.checkOrderCodeUnique(salOrder);
        return info != null && !info.getOrderId().equals(orderId);
    }

    @Override
    @Transactional
    public SalOrder createWithLines(SalOrderCreateRequest req)
    {
        SalOrder order = req.getOrder();
        validateOrderCode(order);
        // 建单即待接单（V161），忽略前端可能传入的状态；人工接单后才 CONFIRMED
        order.setStatus(SalOrderStatus.PENDING_ACCEPT.getCode());
        normalizeOrderDimensions(order);
        if (order.getSampleFlag() == null) order.setSampleFlag("N");
        if (order.getSource() == null) order.setSource(SalConstants.SOURCE_DIRECT);
        // 人工建单必须指定供方主体（导出单据抬头取值）；CRM 等外部来源允许后续接单时补选
        if (SalConstants.SOURCE_DIRECT == order.getSource() && StringUtils.isEmpty(order.getSignCompany()))
        {
            throw new ServiceException("请选择供方主体");
        }
        order.setCreateBy(SecurityUtils.getUsername());
        order.setCreateTime(DateUtils.getNowDate());
        salOrderMapper.insertSalOrder(order);
        saveLines(order, req.getLines(), true);
        return order;
    }

    @Override
    @Transactional
    public SalOrder createFromCrm(CrmOrderCreateRequest req)
    {
        SalOrder order = new SalOrder();
        order.setOrderCode(StringUtils.isEmpty(req.getOrderCode())
                ? autoCodeGenerator.genSerialCode("ORDER_NO", "")
                : req.getOrderCode());
        order.setOrderName(req.getOrderName());
        order.setClientName(req.getClientName());
        order.setClientCode(req.getClientCode());
        order.setClientOrderCode(req.getClientOrderCode());
        order.setSalesperson(req.getSalesperson());
        order.setOrderDate(req.getOrderDate() != null ? req.getOrderDate() : DateUtils.getNowDate());
        order.setRequestDate(req.getRequestDate());
        order.setRemark(req.getRemark());
        order.setOrderType(SalOrderType.STANDARD.getCode());
        order.setSampleFlag(NO);
        order.setOutsourceFlag(NO);
        order.setPackageFlag(NO);
        // CRM 推单同样落待接单，需 MES 内人工接单（createWithLines 还会再强制一次）
        order.setStatus(SalOrderStatus.PENDING_ACCEPT.getCode());
        order.setSource(SalConstants.SOURCE_CRM);
        order.setSourceSystem(SalConstants.SYSTEM_CRM);
        order.setClientId(resolveClientId(order.getClientCode(), order.getClientName(), SalConstants.SYSTEM_CRM));

        if (req.getLines() == null || req.getLines().isEmpty())
        {
            throw new ServiceException("CRM 推单至少需要一行明细");
        }
        List<SalOrderLine> lines = new java.util.ArrayList<>();
        for (CrmOrderLineDTO dto : req.getLines())
        {
            lines.add(buildLineFromCrm(dto));
        }
        SalOrderCreateRequest payload = new SalOrderCreateRequest();
        payload.setOrder(order);
        payload.setLines(lines);
        return createWithLines(payload);
    }

    /** CRM 明细行 productCode -> 反查物料填充 productId/name/单位 */
    private SalOrderLine buildLineFromCrm(CrmOrderLineDTO dto)
    {
        MdItem query = new MdItem();
        query.setItemCode(dto.getProductCode());
        List<MdItem> items = mdItemMapper.selectMdItemList(query);
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("物料编码不存在:" + dto.getProductCode());
        }
        MdItem item = items.get(0);
        SalOrderLine line = new SalOrderLine();
        line.setProductId(item.getItemId());
        line.setProductCode(item.getItemCode());
        line.setProductName(item.getItemName());
        line.setProductSpc(item.getSpecification());
        line.setUnitOfMeasure(item.getUnitOfMeasure());
        line.setQuantity(dto.getQuantity());
        line.setUnitPrice(dto.getUnitPrice());
        line.setRequestDate(dto.getRequestDate());
        line.setRemark(dto.getRemark());
        return line;
    }

    // ==================== ERP 采购单下发 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalOrder receiveFromErp(ErpOrderReceiveRequest req)
    {
        String system = StringUtils.isEmpty(req.getSourceSystem()) ? SalConstants.SYSTEM_ERP : req.getSourceSystem();
        log.info("接收ERP采购单{}：sourceOrderType={}", req.getExternalOrderNo(), req.getSourceOrderType());
        SalOrder existing = salOrderMapper.selectSalOrderByExternalNo(system, req.getExternalOrderNo());
        SalOrder order;
        if (existing == null)
        {
            order = new SalOrder();
            order.setOrderCode(autoCodeGenerator.genSerialCode("ORDER_NO", ""));
            order.setSource(SalConstants.SOURCE_ERP);
            order.setSourceSystem(system);
            order.setExternalOrderNo(req.getExternalOrderNo());
            order.setExternalVersion(req.getExternalVersion() == null ? 1 : req.getExternalVersion());
            order.setStatus(SalOrderStatus.PENDING_ACCEPT.getCode());
            order.setAcceptStatus("PENDING");
            order.setOrderType(SalOrderType.STANDARD.getCode());
            order.setSampleFlag(NO);
            order.setOutsourceFlag(NO);
            order.setPackageFlag(NO);
            fillErpHeader(order, req);
            order.setCreateBy(SecurityUtils.getUsername());
            order.setCreateTime(DateUtils.getNowDate());
            salOrderMapper.insertSalOrder(order);
        }
        else
        {
            assertErpUpdatable(existing, "重发");
            order = existing;
            int version = Math.max(nvl(existing.getExternalVersion()), nvl(req.getExternalVersion())) + 1;
            fillErpHeader(order, req);
            order.setExternalVersion(version);
            order.setUpdateBy(SecurityUtils.getUsername());
            order.setUpdateTime(DateUtils.getNowDate());
            salOrderMapper.updateSalOrder(order);
            // 表头更新后再重置接单/打回痕迹，避免被 updateSalOrder 的旧状态覆盖
            salOrderMapper.resetForErpResend(order.getOrderId(), order.getFactoryId(), version,
                    order.getClientOrderCode(), SecurityUtils.getUsername(), DateUtils.getNowDate());
            order.setStatus(SalOrderStatus.PENDING_ACCEPT.getCode());
            order.setAcceptStatus("PENDING");
            order.setRejectReason(null);
            order.setRejectBy(null);
            order.setRejectTime(null);
            salOrderLineMapper.deleteSalOrderLineByOrderId(order.getOrderId());
        }

        List<SalOrderLine> lines = new ArrayList<>();
        for (ErpOrderLineRequest dto : req.getLines())
        {
            lines.add(buildLineFromErp(dto));
        }
        saveLines(order, lines, true);
        // ERP / SRM 两端单据号分别留痕
        externalDocService.recordOrder(system, order);
        return order;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalOrder cancelFromErp(ErpOrderCancelRequest req)
    {
        String no = req == null ? null : req.getExternalOrderNo();
        if (StringUtils.isEmpty(no)) throw new ServiceException("ERP采购单号不能为空");
        SalOrder order = salOrderMapper.selectSalOrderByExternalNo(SalConstants.SYSTEM_ERP, no);
        if (order == null) throw new ServiceException("MES 未找到该 ERP 采购单对应的销售订单：" + no);
        if (!SalOrderStatus.PENDING_ACCEPT.is(order.getStatus()))
        {
            SalOrderStatus current = SalOrderStatus.fromCode(order.getStatus());
            throw new ServiceException("工厂当前状态为" + (current == null ? "已处理" : current.getInfo())
                    + "，不允许撤回下发；如需作废请联系工厂按内部流程处理");
        }
        // 已派生工单说明工厂已开始备产，作废会让工单成孤儿，必须拒绝
        assertNoDerivedWorkorder(order.getOrderId(), "撤回");
        String operator = SecurityUtils.getUsername();
        salOrderMapper.updateStatusDirect(order.getOrderId(), SalOrderStatus.CANCEL.getCode(),
                operator, DateUtils.getNowDate());
        salOrderMapper.insertStatusLog(order.getOrderId(), order.getOrderCode(), order.getStatus(),
                SalOrderStatus.CANCEL.getCode(),
                StringUtils.isEmpty(req.getReason()) ? "ERP撤回下发" : req.getReason(), operator);
        order.setStatus(SalOrderStatus.CANCEL.getCode());
        return order;
    }

    @Override
    public Long acceptOrderWithSync(Long orderId, SalOrderAcceptRequest req)
    {
        return lockTemplate.executeWithResult("sal:order:accept:" + orderId, 5,
                () -> txTemplate.execute(status -> doAccept(orderId, req)));
    }

    @Override
    public Long rejectOrder(Long orderId, String reason)
    {
        return lockTemplate.executeWithResult("sal:order:reject:" + orderId, 5,
                () -> txTemplate.execute(status -> doReject(orderId, reason)));
    }

    private Long doAccept(Long orderId, SalOrderAcceptRequest req)
    {
        SalOrder order = mustExist(orderId);
        if (!SalOrderStatus.PENDING_ACCEPT.is(order.getStatus())
                && !SalOrderStatus.REJECTED.is(order.getStatus()))
        {
            throw new ServiceException("仅待接单/已打回订单可接单");
        }
        applyAcceptDates(order, req);
        applyAcceptSalesperson(order, req);
        applyAcceptSignCompany(order, req);
        // 接单时确认 MES 客户/产品，首次建立两系统映射，后续默认关联且允许调整
        // 必须先落库映射再校验必填项，否则 ERP/SRM 单据会因 clientId/productId 未回填而校验失败
        applyAcceptMappings(orderId, order, req);
        SalOrder fresh = mustExist(orderId);
        // 外部单据的 MES 物料在接单时才落定，工艺路线随之重新解析，接单前不产生路线快照
        if (isExternalSystem(fresh.getSourceSystem()))
        {
            applyAcceptLineRoutes(fresh);
        }
        validateAcceptable(fresh);
        boolean fromErp = SalConstants.SYSTEM_ERP.equals(fresh.getSourceSystem());

        SalOrder update = new SalOrder();
        update.setOrderId(orderId);
        update.setStatus(SalOrderStatus.CONFIRMED.getCode());
        update.setUpdateBy(SecurityUtils.getUsername());
        update.setUpdateTime(DateUtils.getNowDate());
        if (fromErp)
        {
            update.setAcceptStatus("ACCEPTED");
            update.setAcceptTime(DateUtils.getNowDate());
            salOrderMapper.clearRejectForAccept(orderId, fresh.getFactoryId(),
                    SecurityUtils.getUsername(), DateUtils.getNowDate());
        }
        salOrderMapper.updateSalOrder(update);
        // 跟单：销售订单接单 → 生成销售跟进任务
        proFollowService.onSalesOrderAccepted(fresh);
        if (!fromErp) return null;

        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(orderId);
        String payload = ErpCallbackPayload.orderAccept(mustExist(orderId), lines, SecurityUtils.getUsername());
        return syncTaskService.enqueue(ErpCallbackPaths.BIZ_ORDER_ACCEPT, orderId, fresh.getExternalOrderNo(),
                ErpCallbackPaths.PURCHASE_ACCEPT, payload, ErpCallbackPaths.SYSTEM_ERP);
    }

    /**
     * 接单时确认 MES 客户与产品：
     *  - 客户/产品按外部名称自动匹配 MES 主数据，不存在则按名称自动建档
     *  - 首次建立「外部编码 → MES ID」映射，后续接单默认带出且允许调整
     */
    private void applyAcceptMappings(Long orderId, SalOrder order, SalOrderAcceptRequest req)
    {
        String system = order.getSourceSystem();
        Long clientId = req == null ? null : req.getClientId();
        if (clientId == null) clientId = order.getClientId();
        if (clientId == null && isExternalSystem(system))
        {
            clientId = lookupMapping(system, "CLIENT", order.getClientCode(), order.getClientName());
        }
        // 外部客户在 MES 不存在时按名称自动建档，接单不再依赖人工先维护客户主数据
        if (clientId == null) clientId = resolveOrCreateClient(order, system);
        if (clientId != null)
        {
            applyClientMapping(orderId, order, system, clientId);
        }
        List<String> missing = applyLineMappings(orderId, system, collectLineProducts(req));
        if (!missing.isEmpty())
        {
            throw new ServiceException("以下产品无法匹配或创建 MES 物料，请检查产品名称："
                    + String.join("、", missing));
        }
    }

    /** 表头客户落库 + 记录「外部客户编码/名称 → MES 客户」映射 */
    private void applyClientMapping(Long orderId, SalOrder order, String system, Long clientId)
    {
        SalOrder upd = new SalOrder();
        upd.setOrderId(orderId);
        upd.setClientId(clientId);
        salOrderMapper.updateSalOrder(upd);
        order.setClientId(clientId);
        if (StringUtils.isEmpty(system)) return;
        String extCode = StringUtils.isNotEmpty(order.getClientCode())
                ? order.getClientCode() : order.getClientName();
        if (StringUtils.isNotEmpty(extCode))
        {
            upsertMapping(system, "CLIENT", order.getClientCode(), extCode, clientId);
        }
    }

    /** 明细产品落库 + 记录「外部产品编码/名称 → MES 物料」映射，返回仍无法解析的 ERP/SRM 行 */
    private List<String> applyLineMappings(Long orderId, String system, Map<Long, Long> lineProducts)
    {
        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(orderId);
        List<String> missing = new ArrayList<>();
        for (SalOrderLine line : lines)
        {
            Long productId = lineProducts.get(line.getLineId());
            // 外部单据接单时按外部名称重新匹配/建档，不沿用接单前可能误匹配的 MES 物料
            if (productId == null && !isExternalSystem(system)) productId = line.getProductId();
            MdItem item = productId == null
                    ? resolveOrCreateItem(line, system) : mdItemMapper.selectMdItemById(productId);
            if (item == null)
            {
                if (productId != null) throw new ServiceException("MES 物料不存在:" + productId);
                missing.add(StringUtils.isNotEmpty(line.getProductName())
                        ? line.getProductName() : "第" + line.getLineNo() + "行产品");
                continue;
            }
            // 该行 MES 物料发生变化时，按外部产品名称留痕「名称 → MES 物料」映射
            boolean needMapping = !Objects.equals(line.getProductId(), item.getItemId());
            String extName = line.getProductName() == null ? null : line.getProductName().trim();

            SalOrderLine patch = new SalOrderLine();
            patch.setLineId(line.getLineId());
            patch.setProductId(item.getItemId());
            patch.setProductCode(item.getItemCode());
            // 源产品名称不改写（外部单保留 ERP/SRM 名称），MES 物料名称单独落列
            patch.setMesProductName(item.getItemName());
            patch.setUnitOfMeasure(item.getUnitOfMeasure());
            patch.setUnitName(item.getUnitName());
            salOrderLineMapper.updateSalOrderLine(patch);

            if (needMapping && StringUtils.isNotEmpty(system) && StringUtils.isNotEmpty(extName))
            {
                upsertMapping(system, "ITEM", extName, extName, item.getItemId());
            }
        }
        return missing;
    }

    /**
     * 接单时重新解析外部单据明细的工艺路线：先清掉接单前可能残留的路线，
     * 再按落定后的 MES 物料与订单维度解析，未匹配到路线时保持为空。
     */
    private void applyAcceptLineRoutes(SalOrder order)
    {
        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(order.getOrderId());
        if (lines == null || lines.isEmpty()) return;
        for (SalOrderLine line : lines)
        {
            line.setRouteProductId(null);
            line.setRouteCode(null);
            line.setRouteName(null);
        }
        resolveLinesRoute(order, lines);
        for (SalOrderLine line : lines)
        {
            salOrderLineMapper.updateSalOrderLineRoute(line);
        }
    }

    /** 客户：映射表 → 名称精确匹配 → 按外部名称自动建档 */
    private Long resolveOrCreateClient(SalOrder order, String system)
    {
        String name = order.getClientName();
        if (StringUtils.isEmpty(name)) return null;
        String trimmed = name.trim();
        if (StringUtils.isNotEmpty(system))
        {
            Long mapped = lookupMapping(system, "CLIENT", order.getClientCode(), trimmed);
            if (mapped != null) return mapped;
        }
        MdClient matched = findClientByName(trimmed);
        if (matched != null) return matched.getClientId();

        MdClient client = new MdClient();
        client.setClientCode(uniqueClientCode(order.getClientCode()));
        client.setClientName(trimmed);
        client.setClientType(order.getBusinessLine());
        client.setEnableFlag("1");
        client.setRemark("销售订单接单自动建档");
        client.setCreateBy(SecurityUtils.getUsername());
        client.setCreateTime(DateUtils.getNowDate());
        insertClientWithFallback(client);
        return client.getClientId();
    }

    /** 客户编码唯一键为全局约束：并发或跨工厂撞码时换自动编码重试一次 */
    private void insertClientWithFallback(MdClient client)
    {
        try
        {
            mdClientMapper.insertMdClient(client);
        }
        catch (org.springframework.dao.DuplicateKeyException e)
        {
            client.setClientCode("C" + DateUtils.dateTimeNow("yyyyMMddHHmmssSSS") + (System.nanoTime() & 0x3ff));
            mdClientMapper.insertMdClient(client);
        }
    }

    private MdClient findClientByName(String name)
    {
        MdClient query = new MdClient();
        query.setClientName(name);
        List<MdClient> list = mdClientMapper.selectMdClientList(query);
        if (list == null) return null;
        for (MdClient client : list)
        {
            if (name.equals(client.getClientName())) return client;
        }
        return null;
    }

    /** 客户编码：优先沿用 ERP 编码，为空或已占用时自动生成 */
    private String uniqueClientCode(String preferred)
    {
        String code = StringUtils.isNotEmpty(preferred) ? preferred.trim() : null;
        if (StringUtils.isNotEmpty(code) && code.length() <= 64)
        {
            MdClient query = new MdClient();
            query.setClientCode(code);
            if (mdClientMapper.checkClientCodeUnique(query) == null) return code;
        }
        return "C" + DateUtils.dateTimeNow("yyyyMMddHHmmssSSS");
    }

    /** 产品：人工名称映射 → MES 产品名称精确匹配 → 按外部名称自动建档（不比较编码/规格/尺寸） */
    private MdItem resolveOrCreateItem(SalOrderLine line, String system)
    {
        String name = line.getProductName();
        if (StringUtils.isEmpty(name)) return null;
        String trimmed = name.trim();
        if (isExternalSystem(system))
        {
            // 仅使用外部产品名称查找人工关联关系，不再按产品编码匹配
            Long mapped = lookupMapping(system, "ITEM", null, trimmed);
            if (mapped != null)
            {
                MdItem item = mdItemMapper.selectMdItemById(mapped);
                if (item != null) return item;
            }
        }
        MdItem matched = matchItemByName(trimmed);
        if (matched != null) return matched;
        return createItemFromLine(line, trimmed);
    }

    /** 按产品名称精确匹配 MES 物料：不考虑编码/规格/产品尺寸，多命中时取启用且最早创建的一条 */
    private MdItem matchItemByName(String trimmedName)
    {
        MdItem query = new MdItem();
        query.setItemName(trimmedName);
        MdItem hit = null;
        for (MdItem candidate : mdItemMapper.selectMdItemList(query))
        {
            String candidateName = candidate.getItemName();
            if (candidateName == null || !trimmedName.equals(candidateName.trim())) continue;
            if (hit == null)
            {
                hit = candidate;
                continue;
            }
            boolean candidateEnabled = "1".equals(candidate.getEnableFlag());
            boolean hitEnabled = "1".equals(hit.getEnableFlag());
            if (candidateEnabled != hitEnabled)
            {
                if (candidateEnabled) hit = candidate;
                continue;
            }
            if (candidate.getItemId() != null && hit.getItemId() != null
                    && candidate.getItemId() < hit.getItemId())
            {
                hit = candidate;
            }
        }
        return hit;
    }

    /** 按销售明细自动创建 MES 物料：名称/规格/单位取外部单据；无外部编码时由 MES 生成正式编码 */
    private MdItem createItemFromLine(SalOrderLine line, String trimmedName)
    {
        String unitName = StringUtils.isNotEmpty(line.getUnitName())
                ? line.getUnitName() : line.getUnitOfMeasure();
        if (StringUtils.isEmpty(unitName)) unitName = "个";

        MdItem item = new MdItem();
        item.setItemCode(uniqueItemCode(line.getProductCode()));
        item.setItemName(trimmedName);
        item.setSpecification(StringUtils.isNotEmpty(line.getProductSpc())
                ? line.getProductSpc() : line.getProductSize());
        item.setImageUrl(line.getProductPhoto());
        item.setProductSize(line.getProductSize());
        item.setPrintingReq(line.getPrintingReq());
        item.setUnitOfMeasure(StringUtils.isNotEmpty(line.getUnitOfMeasure())
                ? line.getUnitOfMeasure() : unitName);
        item.setUnitName(unitName);
        item.setEnableFlag("1");
        item.setRemark("销售订单接单自动建档");
        // 自动建档默认归入「纸袋成品」分类，避免物料无分类导致主数据页面按分类查不到
        MdItemType defaultType = resolveDefaultItemType();
        if (defaultType != null)
        {
            item.setItemTypeId(defaultType.getItemTypeId());
            item.setItemTypeCode(defaultType.getItemTypeCode());
            item.setItemTypeName(defaultType.getItemTypeName());
        }
        item.setCreateBy(SecurityUtils.getUsername());
        item.setCreateTime(DateUtils.getNowDate());
        insertItemWithFallback(item);
        return item;
    }

    /** 自动建档默认分类：按编码匹配「纸袋成品」，未命中时按名称兜底（不写死自增ID） */
    private MdItemType resolveDefaultItemType()
    {
        MdItemType query = new MdItemType();
        query.setItemTypeCode(DEFAULT_ITEM_TYPE_CODE);
        List<MdItemType> list = mdItemTypeMapper.selectMdItemTypeList(query);
        if (list == null || list.isEmpty()) return null;
        for (MdItemType t : list)
        {
            if (DEFAULT_ITEM_TYPE_CODE.equals(t.getItemTypeCode())) return t;
        }
        for (MdItemType t : list)
        {
            if (DEFAULT_ITEM_TYPE_NAME.equals(t.getItemTypeName())) return t;
        }
        return list.get(0);
    }

    /** 物料编码唯一键为全局约束：并发或跨工厂撞码时换自动编码重试一次 */
    private void insertItemWithFallback(MdItem item)
    {
        try
        {
            mdItemMapper.insertMdItem(item);
        }
        catch (org.springframework.dao.DuplicateKeyException e)
        {
            item.setItemCode("FIN" + DateUtils.dateTimeNow("yyyyMMddHHmmssSSS") + (System.nanoTime() & 0x3ff));
            mdItemMapper.insertMdItem(item);
        }
    }

    /** 物料编码：优先沿用 ERP 编码，为空或已占用时自动生成 */
    private String uniqueItemCode(String preferred)
    {
        String code = StringUtils.isNotEmpty(preferred) ? preferred.trim() : null;
        if (StringUtils.isNotEmpty(code) && code.length() <= 64)
        {
            MdItem query = new MdItem();
            query.setItemCode(code);
            if (mdItemMapper.checkItemCodeUnique(query) == null) return code;
        }
        return "FIN" + DateUtils.dateTimeNow("yyyyMMddHHmmssSSS");
    }

    private Map<Long, Long> collectLineProducts(SalOrderAcceptRequest req)
    {
        Map<Long, Long> lineProducts = new HashMap<>();
        if (req == null || req.getLines() == null) return lineProducts;
        for (SalOrderAcceptRequest.LineDate l : req.getLines())
        {
            if (l.getLineId() != null && l.getProductId() != null)
            {
                lineProducts.put(l.getLineId(), l.getProductId());
            }
        }
        return lineProducts;
    }

    private boolean isExternalSystem(String system)
    {
        return "ERP".equals(system) || "SRM".equals(system);
    }

    private void upsertMapping(String system, String entityType, String externalId,
                               String externalCode, Long localId)
    {
        com.ruoyi.system.domain.mes.sys.SysExternalMapping mapping =
                new com.ruoyi.system.domain.mes.sys.SysExternalMapping();
        mapping.setSystemCode(system);
        mapping.setEntityType(entityType);
        mapping.setFactoryId(SecurityUtils.getFactoryId());
        mapping.setExternalId(externalId);
        mapping.setExternalCode(externalCode);
        mapping.setLocalId(localId);
        externalMappingMapper.upsertExternalMapping(mapping);
    }

    @Override
    public Map<String, Object> buildAcceptDefaults(Long orderId)
    {
        SalOrder order = mustExist(orderId);
        String system = order.getSourceSystem();
        Map<String, Object> result = new HashMap<>();
        Long clientId = order.getClientId();
        if (clientId == null && isExternalSystem(system))
        {
            clientId = lookupMapping(system, "CLIENT", order.getClientCode(), order.getClientName());
        }
        result.put("clientId", clientId);
        if (clientId != null)
        {
            MdClient client = mdClientMapper.selectMdClientByClientId(clientId);
            result.put("clientName", client == null ? null : client.getClientName());
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (SalOrderLine line : salOrderLineMapper.selectSalOrderLineByOrderId(orderId))
        {
            Map<String, Object> row = new HashMap<>();
            row.put("lineId", line.getLineId());
            Long productId = line.getProductId();
            if (productId == null && isExternalSystem(system))
            {
                // 仅按外部产品名称匹配，不使用产品编码
                productId = lookupMapping(system, "ITEM", null, line.getProductName());
            }
            row.put("productId", productId);
            if (productId != null)
            {
                MdItem item = mdItemMapper.selectMdItemById(productId);
                if (item != null)
                {
                    row.put("productCode", item.getItemCode());
                    row.put("productName", item.getItemName());
                    row.put("unitOfMeasure", item.getUnitOfMeasure());
                }
            }
            rows.add(row);
        }
        result.put("lines", rows);
        return result;
    }

    /** 按外部编码优先、外部名称兜底查映射 */
    private Long lookupMapping(String system, String entityType, String code, String name)
    {
        for (String key : new String[] { code, name })
        {
            if (StringUtils.isEmpty(key)) continue;
            Long localId = externalMappingMapper.selectLocalId(system, entityType, key);
            if (localId != null) return localId;
        }
        return null;
    }

    private Long doReject(Long orderId, String reason)
    {
        if (StringUtils.isEmpty(reason)) throw new ServiceException("打回原因不能为空");
        SalOrder order = mustExist(orderId);
        if (!SalConstants.SYSTEM_ERP.equals(order.getSourceSystem()))
        {
            throw new ServiceException("仅ERP下发订单可打回");
        }
        if (!SalOrderStatus.PENDING_ACCEPT.is(order.getStatus())
                && !SalOrderStatus.REJECTED.is(order.getStatus()))
        {
            throw new ServiceException("仅待接单/已打回订单可打回");
        }
        SalOrder update = new SalOrder();
        update.setOrderId(orderId);
        update.setStatus(SalOrderStatus.REJECTED.getCode());
        update.setAcceptStatus("REJECTED");
        update.setRejectReason(reason);
        update.setRejectBy(SecurityUtils.getUsername());
        update.setRejectTime(DateUtils.getNowDate());
        update.setUpdateBy(SecurityUtils.getUsername());
        update.setUpdateTime(DateUtils.getNowDate());
        salOrderMapper.updateSalOrder(update);

        String payload = ErpCallbackPayload.orderReject(mustExist(orderId), reason, SecurityUtils.getUsername());
        return syncTaskService.enqueue(ErpCallbackPaths.BIZ_ORDER_REJECT, orderId, order.getExternalOrderNo(),
                ErpCallbackPaths.PURCHASE_ACCEPT, payload, ErpCallbackPaths.SYSTEM_ERP);
    }

    /** 接单时确认业务员：外部系统只保留名称，不强制关联 MES 员工账号 */
    private void applyAcceptSalesperson(SalOrder order, SalOrderAcceptRequest req)
    {
        String salesperson = req == null ? null : req.getSalesperson();
        if (StringUtils.isNotEmpty(salesperson))
        {
            SalOrder upd = new SalOrder();
            upd.setOrderId(order.getOrderId());
            upd.setSalesperson(salesperson.trim());
            salOrderMapper.updateSalOrder(upd);
            order.setSalesperson(salesperson.trim());
            return;
        }
        if (StringUtils.isEmpty(order.getSalesperson()))
        {
            throw new ServiceException("请填写业务员（ERP采购单未提供业务员）");
        }
    }

    /** 接单时确认供方主体：ERP 未匹配到供方时由人工补选 */
    private void applyAcceptSignCompany(SalOrder order, SalOrderAcceptRequest req)
    {
        String signCompany = req == null ? null : req.getSignCompany();
        if (StringUtils.isEmpty(signCompany) || signCompany.equals(order.getSignCompany())) return;
        SalOrder upd = new SalOrder();
        upd.setOrderId(order.getOrderId());
        upd.setSignCompany(signCompany);
        upd.setUpdateBy(SecurityUtils.getUsername());
        upd.setUpdateTime(DateUtils.getNowDate());
        salOrderMapper.updateSalOrder(upd);
        order.setSignCompany(signCompany);
    }

    /** 接单时调整交期（整单 + 行级），所有来源订单均允许；未变更不视为调整 */
    private void applyAcceptDates(SalOrder order, SalOrderAcceptRequest req)
    {
        if (req == null) return;
        boolean headerChanged = req.getRequestDate() != null && !sameDay(req.getRequestDate(), order.getRequestDate());
        List<SalOrderAcceptRequest.LineDate> lineChanges = new ArrayList<>();
        if (req.getLines() != null)
        {
            for (SalOrderAcceptRequest.LineDate row : req.getLines())
            {
                if (row.getLineId() == null || row.getRequestDate() == null) continue;
                SalOrderLine line = salOrderLineMapper.selectSalOrderLineByLineId(row.getLineId());
                if (line == null || !order.getOrderId().equals(line.getOrderId()))
                {
                    throw new ServiceException("明细行不属于当前订单");
                }
                if (!sameDay(row.getRequestDate(), line.getRequestDate())) lineChanges.add(row);
            }
        }
        if (headerChanged)
        {
            SalOrder dateUpdate = new SalOrder();
            dateUpdate.setOrderId(order.getOrderId());
            dateUpdate.setRequestDate(req.getRequestDate());
            dateUpdate.setUpdateBy(SecurityUtils.getUsername());
            dateUpdate.setUpdateTime(DateUtils.getNowDate());
            salOrderMapper.updateSalOrder(dateUpdate);
        }
        for (SalOrderAcceptRequest.LineDate row : lineChanges)
        {
            SalOrderLine lineUpdate = new SalOrderLine();
            lineUpdate.setLineId(row.getLineId());
            lineUpdate.setRequestDate(row.getRequestDate());
            lineUpdate.setUpdateBy(SecurityUtils.getUsername());
            lineUpdate.setUpdateTime(DateUtils.getNowDate());
            salOrderLineMapper.updateSalOrderLine(lineUpdate);
        }
    }

    private boolean sameDay(java.util.Date a, java.util.Date b)
    {
        if (a == null || b == null) return false;
        return DateUtils.parseDateToStr("yyyy-MM-dd", a).equals(DateUtils.parseDateToStr("yyyy-MM-dd", b));
    }

    private void fillErpHeader(SalOrder order, ErpOrderReceiveRequest req)
    {
        order.setExternalOrderId(req.getExternalOrderId());
        // 源订单类型取 SRM 订单 Type，与 MES 自身订单类型（决定工艺路线）分开存放
        if (StringUtils.isNotEmpty(req.getSourceOrderType()))
        {
            order.setSourceOrderType(req.getSourceOrderType());
        }
        order.setOrderName(req.getOrderName());
        order.setClientCode(req.getClientCode());
        // 客户名称 = ERP 销售订单客户名称，接单时按名称匹配/创建 MES 客户
        order.setClientName(req.getClientName());
        // 需方主体 = ERP 采购单需方名称，原样保存（与客户名称区分）
        order.setDemanderName(req.getDemanderName());
        // 客户PO号 = ERP 侧订单编号，与 ERP 采购单号是两个字段：
        // 采购单未关联销售订单时 ERP 不传该值，这里必须留空，不能拿采购单号兜底填充，
        // 否则 MES 里「客户PO号」和「ERP单号」会显示成同一个值，误导业务。
        order.setClientOrderCode(req.getClientOrderCode());
        order.setSalesperson(req.getSalesperson());
        order.setOrderDate(req.getOrderDate() != null ? req.getOrderDate() : DateUtils.getNowDate());
        order.setRequestDate(req.getRequestDate());
        order.setTotalAmount(req.getTotalAmount());
        order.setPaymentMethod(req.getPaymentMethod());
        order.setRemark(req.getRemark());
        // 供方主体 = 销售订单对应主体，ERP 采购单按其供方名称匹配字典 sys_company；
        // 匹配不到时留空，接单环节强制人工选择。
        if (StringUtils.isNotEmpty(req.getSupplierName()))
        {
            String signCompany = matchSignCompany(req.getSupplierName());
            if (StringUtils.isNotEmpty(signCompany)) order.setSignCompany(signCompany);
        }
        Long clientId = resolveClientId(req.getClientCode(), req.getClientName(), SalConstants.SYSTEM_ERP);
        if (clientId != null) order.setClientId(clientId);
    }

    /**
     * 供方名称匹配 sys_company 字典：去掉半角/全角空白后精确比对。
     * ERP 传的名称常带首尾或中间空格，直接精确匹配会漏；不做别名/模糊匹配，保持口径精准。
     */
    private String matchSignCompany(String supplierName)
    {
        String name = stripWhitespace(supplierName);
        if (StringUtils.isEmpty(name)) return null;
        String value = DictUtils.getDictValue("sys_company", name);
        if (StringUtils.isNotEmpty(value)) return value;
        // 字典标签本身含空格时，逐个去空格后比对
        List<SysDictData> dicts = DictUtils.getDictCache("sys_company");
        if (dicts == null) return null;
        for (SysDictData dict : dicts)
        {
            if (name.equals(stripWhitespace(dict.getDictLabel()))) return dict.getDictValue();
        }
        return null;
    }

    /** 去掉所有空白字符（半角空格/全角空格/制表/换行），仅用于字典名称比对 */
    private static String stripWhitespace(String text)
    {
        if (text == null) return null;
        return text.replaceAll("[\\s\\u3000]+", "");
    }

    private SalOrderLine buildLineFromErp(ErpOrderLineRequest dto)
    {
        SalOrderLine line = new SalOrderLine();
        line.setExternalLineId(dto.getExternalLineId());
        // 产品名称保留 ERP 采购单名称（对单口径一致），映射到的 MES 物料名称另存 mes_product_name
        line.setProductName(dto.getProductName());
        line.setProductPhoto(dto.getProductPhoto());
        // ERP/SRM 的 productCode 实际传的是产品分类（如「纸袋」「柔印机制袋」），不是产品编码，
        // 不能落成 MES 产品编码；接单匹配到 MES 物料后再回填其正式编码
        // 产品尺寸：ERP 可能只传 productSpec 或 productSize，两者互为兜底，保证 MES 侧有值
        line.setProductSpc(StringUtils.isNotEmpty(dto.getProductSpec())
                ? dto.getProductSpec() : dto.getProductSize());
        line.setProductSize(StringUtils.isNotEmpty(dto.getProductSize())
                ? dto.getProductSize() : dto.getProductSpec());
        line.setUnitOfMeasure(dto.getUnit());
        // MES 物料匹配/建档延后到接单环节：接单前只保留外部单据原值，
        // 避免按外部编码误匹配到 MES 物料，导致未接单就出现 MES 产品名称与工艺路线
        line.setQuantity(dto.getQuantity());
        line.setUnitPrice(dto.getUnitPrice());
        line.setRequestDate(dto.getRequestDate());
        // 材质/印刷/工艺 三字段分别落列（ERP 采购单来源订单明细下发）
        line.setMaterial(dto.getMaterial());
        line.setPrintingMode(dto.getPrintingMode());
        line.setProcessTxt(dto.getProcessTxt());
        // printing_req 保留「材质；印刷」合并值，兼容历史页面与产品自动建档
        line.setPrintingReq(joinMaterialPrinting(dto.getMaterial(), dto.getPrintingMode(), dto.getPrintingReq()));
        // 包装方式（ERP PackingModeTxt）优先落到包装要求，兼容旧字段 packageReq
        line.setPackageReq(StringUtils.isNotEmpty(dto.getPackingModeTxt())
                ? dto.getPackingModeTxt() : dto.getPackageReq());
        line.setShippingReq(dto.getShippingReq());
        line.setRemark(dto.getRemark());
        return line;
    }

    /**
     * 合并「材质；印刷」为印刷要求；两者都为空时回退旧字段值。
     * 历史数据（旧 ERP 只传合并 material）材质列已是整合文本、印刷列为空，直接回退原值，避免重复拼接。
     */
    private static String joinMaterialPrinting(String material, String printingMode, String fallback)
    {
        if (StringUtils.isEmpty(material) && StringUtils.isEmpty(printingMode)) return fallback;
        if (StringUtils.isEmpty(printingMode)) return material;
        if (StringUtils.isEmpty(material)) return printingMode;
        return material + "；" + printingMode;
    }

    /** 客户匹配：映射表 → 客户编码 → 客户名称精确匹配，未匹配返回 null（接单前需补主数据） */
    private Long resolveClientId(String clientCode, String clientName, String system)
    {
        if (StringUtils.isNotEmpty(clientCode))
        {
            Long mapped = externalMappingMapper.selectLocalId(system, "CLIENT", clientCode);
            if (mapped != null) return mapped;
            MdClient query = new MdClient();
            query.setClientCode(clientCode);
            List<MdClient> list = mdClientMapper.selectMdClientList(query);
            if (list != null && !list.isEmpty()) return list.get(0).getClientId();
        }
        if (StringUtils.isNotEmpty(clientName))
        {
            MdClient query = new MdClient();
            query.setClientName(clientName);
            List<MdClient> list = mdClientMapper.selectMdClientList(query);
            if (list != null)
            {
                for (MdClient client : list)
                {
                    if (clientName.equals(client.getClientName())) return client.getClientId();
                }
            }
        }
        return null;
    }

    private void assertErpUpdatable(SalOrder order, String action)
    {
        // CANCEL 允许重发：ERP 撤回下发后单据仍归 ERP 所有，重新下发视为复活原单
        if (!SalOrderStatus.PENDING_ACCEPT.is(order.getStatus())
                && !SalOrderStatus.REJECTED.is(order.getStatus())
                && !SalOrderStatus.CONFIRMED.is(order.getStatus())
                && !SalOrderStatus.CANCEL.is(order.getStatus()))
        {
            throw new ServiceException("ERP采购单已投产，不可" + action + "；如需变更请联系工厂处理");
        }
        assertNoDerivedWorkorder(order.getOrderId(), action);
    }

    private int nvl(Integer value)
    {
        return value == null ? 0 : value;
    }

    @Override
    @Transactional
    public SalOrder updateWithLines(SalOrderCreateRequest req)
    {
        SalOrder order = req.getOrder();
        if (order.getOrderId() == null) throw new ServiceException("订单ID不能为空");
        validateOrderCode(order);
        SalOrder existing = salOrderMapper.selectSalOrderByOrderId(order.getOrderId());
        if (existing == null) throw new ServiceException("销售订单不存在");
        if (!SalOrderStatus.PENDING_ACCEPT.is(existing.getStatus())
                && !SalOrderStatus.CONFIRMED.is(existing.getStatus())) {
            throw new ServiceException("仅待接单/已确认订单可修改,生产中已派生工单不可改,如需调整请取消后重建");
        }
        assertNoDerivedWorkorder(order.getOrderId(), "修改");
        normalizeOrderDimensions(order);
        if (StringUtils.isEmpty(order.getSignCompany())) throw new ServiceException("请选择供方主体");
        order.setStatus(existing.getStatus()); // 状态不允许经编辑接口篡改
        // 审核历史列为留存字段,不允许经编辑接口覆写,强制以库中值为准
        order.setApproveBy(existing.getApproveBy());
        order.setApproveTime(existing.getApproveTime());
        order.setApproveRemark(existing.getApproveRemark());
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(DateUtils.getNowDate());
        salOrderMapper.updateSalOrder(order);
        // 待接单/已确认且未派生工单才可整单改单,全量替换行（派生工单即使未开工也被上面闸门拦截，避免工单引用成孤儿）
        salOrderLineMapper.deleteSalOrderLineByOrderId(order.getOrderId());
        saveLines(order, req.getLines(), true);
        return order;
    }

    @Override
    public SalOrder getDetail(Long orderId)
    {
        SalOrder order = salOrderMapper.selectSalOrderByOrderId(orderId);
        if (order == null) return null;
        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(orderId);
        if (lines != null)
        {
            for (SalOrderLine line : lines)
            {
                fillConvertible(line);
            }
        }
        enrichOrderProgress(List.of(order));
        order.setLines(lines);
        return order;
    }

    @Override
    public void enrichOrderProgress(List<SalOrder> list)
    {
        if (list == null || list.isEmpty()) return;
        List<Long> ids = list.stream().map(SalOrder::getOrderId).collect(Collectors.toList());
        Map<Long, Integer> pmap = new HashMap<>();
        for (SalOrderProgressRow r : salOrderMapper.selectProgressByOrderIds(ids))
        {
            pmap.put(r.getOrderId(), r.getProgressPercent());
        }
        Map<Long, Integer> wmap = new HashMap<>();
        List<SalOrderWorkorderCountRow> crows = salOrderMapper.selectWorkorderCountsByOrderIds(ids);
        if (crows != null)
        {
            for (SalOrderWorkorderCountRow r : crows)
            {
                wmap.put(r.getOrderId(), r.getWorkorderCount() == null ? 0 : r.getWorkorderCount());
            }
        }
        // 无聚合行（无未取消任务/工单）的订单在 SQL 结果中缺席，回填 0
        for (SalOrder o : list)
        {
            o.setProgressPercent(pmap.getOrDefault(o.getOrderId(), 0));
            o.setWorkorderCount(wmap.getOrDefault(o.getOrderId(), 0));
        }
    }

    @Override
    public int closeOrder(Long orderId)
    {
        SalOrder order = mustExist(orderId);
        if (!SalOrderStatus.SHIPPED.is(order.getStatus())) throw new ServiceException("仅已出货订单可结单");
        return updateStatus(orderId, SalOrderStatus.CLOSED.getCode());
    }

    // PENDING_ACCEPT/CONFIRMED/PRODUCING 均可取消（SHIPPED/CLOSED/CANCEL 拦截）
    @Override
    public int cancelOrder(Long orderId)
    {
        return cancelOrder(orderId, null);
    }

    /**
     * 取消订单并级联取消/关闭关联工单（工单取消内部再级联其加工单、采购单）。
     * 取消原因写入状态变更日志，便于追溯。
     */
    @Override
    public int cancelOrder(Long orderId, String reason)
    {
        SalOrder order = mustExist(orderId);
        if (SalOrderStatus.SHIPPED.is(order.getStatus())
                || SalOrderStatus.CLOSED.is(order.getStatus())
                || SalOrderStatus.CANCEL.is(order.getStatus())) {
            throw new ServiceException("已出货/已结单/已取消订单不可取消");
        }
        String cancelReason = StringUtils.isEmpty(reason) ? "销售订单取消" : reason.trim();
        cancelDerivedWorkorders(orderId, cancelReason);
        int rows = updateStatus(orderId, SalOrderStatus.CANCEL.getCode());
        salOrderMapper.insertStatusLog(orderId, order.getOrderCode(), order.getStatus(),
                SalOrderStatus.CANCEL.getCode(), cancelReason, SecurityUtils.getUsername());
        return rows;
    }

    /** 级联取消订单已派生的未取消工单；单张工单取消失败不阻断订单取消，仅记录告警 */
    private void cancelDerivedWorkorders(Long orderId, String reason)
    {
        List<Long> workorderIds = salOrderMapper.selectWorkorderIdsByOrderId(orderId);
        if (workorderIds == null || workorderIds.isEmpty()) return;
        for (Long workorderId : workorderIds)
        {
            try
            {
                proWorkorderService.cancelWorkorder(workorderId, reason);
            }
            catch (Exception e)
            {
                log.warn("订单取消级联工单失败, orderId={}, workorderId={}", orderId, workorderId, e);
            }
        }
    }

    /**
     * 一期人工改状态：允许任意状态互转，只做留痕，不做流转校验。
     * ERP 回写状态不参与判断（一期改为仅展示）。
     */
    @Override
    @Transactional
    public SalOrder changeStatus(Long orderId, String targetStatus, String reason)
    {
        SalOrder order = mustExist(orderId);
        SalOrderStatus target = SalOrderStatus.fromCode(targetStatus);
        if (target == null) throw new ServiceException("无效的目标状态：" + targetStatus);
        String from = order.getStatus();
        if (target.getCode().equals(from)) throw new ServiceException("订单已是该状态，无需变更");

        String operator = SecurityUtils.getUsername();
        salOrderMapper.updateStatusDirect(orderId, target.getCode(), operator, DateUtils.getNowDate());
        salOrderMapper.insertStatusLog(orderId, order.getOrderCode(), from, target.getCode(), reason, operator);
        return salOrderMapper.selectSalOrderByOrderId(orderId);
    }

    @Override
    public int acceptOrder(Long orderId)
    {
        acceptOrderWithSync(orderId, null);
        return 1;
    }

    /**
     * 接单前校验表头与明细必填项，汇总后一次性提示。
     */
    private void validateAcceptable(SalOrder order)
    {
        List<String> missing = new ArrayList<>();
        if (StringUtils.isEmpty(order.getOrderName())) missing.add("表头-订单名称");
        if (StringUtils.isEmpty(order.getSignCompany())) missing.add("表头-供方主体");
        if (order.getClientId() == null) missing.add("表头-客户");
        if (order.getOrderDate() == null) missing.add("表头-订单日期");
        if (order.getRequestDate() == null) missing.add("表头-需求交期");
        List<SalOrderLine> lines = salOrderLineMapper.selectSalOrderLineByOrderId(order.getOrderId());
        if (lines == null || lines.isEmpty()) {
            missing.add("明细-至少一条订单明细");
        } else {
            for (SalOrderLine line : lines) {
                String prefix = "明细第" + (line.getLineNo() == null ? "?" : line.getLineNo()) + "行";
                if (line.getProductId() == null) missing.add(prefix + "-产品");
                if (StringUtils.isEmpty(line.getProductName())) missing.add(prefix + "-产品名称");
                if (StringUtils.isEmpty(line.getUnitOfMeasure())) missing.add(prefix + "-单位");
                if (line.getQuantity() == null || line.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
                    missing.add(prefix + "-数量");
            }
        }
        if (!missing.isEmpty()) {
            throw new ServiceException("接单失败，缺少必填项：" + String.join("；", missing));
        }
    }

    @Override
    @Transactional
    public int deleteSalOrderByOrderIds(Long[] orderIds)
    {
        for (Long orderId : orderIds)
        {
            SalOrder order = salOrderMapper.selectSalOrderByOrderId(orderId);
            if (order == null) continue;
            // 仅待接单/已确认可删:转工单后(PRODUCING 起)删除会使工单 sales_order_line_id 成孤儿
            if (!SalOrderStatus.PENDING_ACCEPT.is(order.getStatus())
                    && !SalOrderStatus.CONFIRMED.is(order.getStatus()))
            {
                throw new ServiceException("订单 " + order.getOrderCode() + " 非待接单/已确认状态,不可删除");
            }
            assertNoDerivedWorkorder(orderId, "删除");
            // 主表软删除，明细行保留以便追溯（列表/详情入口已按 del_flag 过滤）
        }
        return salOrderMapper.deleteSalOrderByOrderIds(orderIds);
    }

    @Override
    public ProWorkorder toWorkorder(SalOrderToWorkorderRequest req)
    {
        validateToWorkorder(req);
        String lockKey = LOCK_PREFIX + req.getLineId();
        // 先锁后事务:锁内显式开 TX,确保可转量快照在锁之后
        return lockTemplate.executeWithResult(lockKey, 5,
                () -> txTemplate.execute(status -> doToWorkorder(req)));
    }

    // ==================== 私有辅助 ====================

    private ProWorkorder doToWorkorder(SalOrderToWorkorderRequest req)
    {
        SalOrderLine line = salOrderLineMapper.selectSalOrderLineByLineId(req.getLineId());
        if (line == null) throw new ServiceException("销售订单明细行不存在");
        SalOrder order = salOrderMapper.selectSalOrderByOrderId(line.getOrderId());
        if (order == null) throw new ServiceException("销售订单不存在");
        if (!SalOrderStatus.CONFIRMED.is(order.getStatus())
                && !SalOrderStatus.PRODUCING.is(order.getStatus())) {
            throw new ServiceException("仅已确认/生产中订单可转工单");
        }

        BigDecimal produced = salOrderLineMapper.sumProducedQtyByLineId(req.getLineId());
        if (produced == null) produced = BigDecimal.ZERO;
        BigDecimal convertible = (line.getQuantity() == null ? BigDecimal.ZERO : line.getQuantity()).subtract(produced);
        if (req.getQuantity().compareTo(convertible) > 0)
        {
            throw new ServiceException("转工单数量超过可转数量(" + convertible + ")");
        }
        ProWorkorder wo = buildWorkorderFromLine(order, line, req);
        // 路线 BOM 不存 itemOrProduct；按物料编码前缀推导默认值
        if (req.getBomList() != null) {
            for (ProWorkorderBom bom : req.getBomList()) {
                if (bom.getItemOrProduct() == null) {
                    String code = bom.getItemCode();
                    if (code != null && code.startsWith("AUX-")) bom.setItemOrProduct("AUXILIARY");
                    else if (code != null && code.startsWith("PACK-")) bom.setItemOrProduct("PACK");
                    else if (code != null && code.startsWith("SEMI-")) bom.setItemOrProduct("SEMI");
                    else bom.setItemOrProduct("RAW");
                }
            }
        }
        return proWorkorderService.createWorkorderWithBom(wo, req.getBomList(), req.getParamList());
    }

    private ProWorkorder buildWorkorderFromLine(SalOrder order, SalOrderLine line, SalOrderToWorkorderRequest req)
    {
        ProWorkorder wo = new ProWorkorder();
        // 生产按 MES 物料执行：工单产品名称优先取 MES 物料名称，源单名称只留在销售明细
        String productLabel = StringUtils.isNotEmpty(line.getMesProductName())
                ? line.getMesProductName() : line.getProductName();
        wo.setWorkorderCode(req.getWorkorderCode());
        wo.setWorkorderName(StringUtils.isNotEmpty(req.getWorkorderName())
                ? req.getWorkorderName()
                : (StringUtils.isNotEmpty(productLabel) ? productLabel : order.getOrderName())
                        + "-" + order.getOrderCode());
        wo.setWorkorderType("SELF");
        wo.setOrderSource("SALES_ORDER");
        wo.setSourceCode(order.getOrderCode());
        wo.setSalesOrderLineId(line.getLineId());
        wo.setProductId(line.getProductId());
        wo.setProductCode(line.getProductCode());
        wo.setProductName(productLabel);
        wo.setProductSpc(line.getProductSpc());
        wo.setUnitOfMeasure(line.getUnitOfMeasure());
        wo.setUnitName(line.getUnitName());
        wo.setQuantity(req.getQuantity());
        wo.setClientId(order.getClientId());
        wo.setClientCode(order.getClientCode());
        wo.setClientName(order.getClientName());
        wo.setSalesperson(order.getSalesperson());
        wo.setOrderDate(order.getOrderDate() != null ? order.getOrderDate() : order.getCreateTime());
        wo.setClientOrderCode(StringUtils.isNotEmpty(req.getClientOrderCode())
                ? req.getClientOrderCode() : order.getClientOrderCode());
        wo.setProductSize(line.getProductSize());
        // 印刷要求 = 销售订单明细的 材质；印刷，工艺单独落「工艺要求」
        wo.setPrintingReq(joinMaterialPrinting(line.getMaterial(), line.getPrintingMode(), line.getPrintingReq()));
        wo.setCraftReq(line.getProcessTxt());
        wo.setRopeSpec(line.getRopeSpec());
        wo.setPackageReq(line.getPackageReq());
        wo.setShippingReq(line.getShippingReq());
        // 扩展属性（分类驱动的动态属性）从销售明细继承到工单（深拷贝避免共享引用）
        wo.setLineAttrs(line.getLineAttrs() == null ? null : new java.util.HashMap<>(line.getLineAttrs()));
        wo.setOrderType(StringUtils.isNotEmpty(order.getOrderType()) ? order.getOrderType() : SalOrderType.STANDARD.getCode());
        wo.setRequestDate(req.getRequestDate() != null ? req.getRequestDate()
                : (line.getRequestDate() != null ? line.getRequestDate() : order.getRequestDate()));
        wo.setRouteProductId(resolveWorkorderRoute(order, line, req));
        wo.setCreateSkuVariant(req.getCreateSkuVariant());
        wo.setSkuCode(req.getSkuCode());
        wo.setSkuName(req.getSkuName());
        wo.setStatus("PREPARE"); // ProConstants 工单初态
        wo.setRemark(req.getRemark() != null ? req.getRemark() : order.getProductionRemark());
        return wo;
    }

    /**
     * 转工单项路线: 请求显式指定 → 订单行存值 → 现场按头维度解析, 三级兜底;
     * 最终路线必须属于该产品, 外发订单还必须含实际外发节点, 否则阻断。
     */
    private Long resolveWorkorderRoute(SalOrder order, SalOrderLine line, SalOrderToWorkorderRequest req)
    {
        Long routeProductId = req.getRouteProductId() != null
                ? req.getRouteProductId() : line.getRouteProductId();
        boolean outsource = YES.equals(order.getOutsourceFlag());
        if (routeProductId == null)
        {
            RouteResolveResult result = proRouteResolveService.resolve(line.getProductId(),
                    order.getOrderType(), order.getOutsourceFlag(), order.getPackageFlag());
            if (result.isHardBlocked()) throw new ServiceException(result.getMessage());
            if (result.isMatched()) return result.getRouteProductId();
            if (outsource)
            {
                throw new ServiceException("外发订单必须选择含外发工序的工艺路线后再转工单: " + line.getProductName());
            }
            return null;
        }
        ProRouteProduct binding = proRouteProductMapper.selectProRouteProductByRecordId(routeProductId);
        if (binding == null || !Objects.equals(binding.getItemId(), line.getProductId()))
        {
            throw new ServiceException("选择的工艺路线不属于该产品: " + line.getProductName());
        }
        if (outsource && !routeHasOutsourceNode(binding.getRouteId()))
        {
            throw new ServiceException("订单标记外发，但所选路线不含外发工序: " + line.getProductName());
        }
        return routeProductId;
    }

    private void saveLines(SalOrder order, List<SalOrderLine> lines, boolean isCreate)
    {
        if (lines == null || lines.isEmpty()) return;
        int lineNo = 1;
        for (SalOrderLine line : lines)
        {
            if (!isCreate) line.setLineId(null);
            line.setOrderId(order.getOrderId());
            line.setLineNo(lineNo++);
            if (line.getQuantity() == null) throw new ServiceException("明细行订单数量不能为空");
            if (line.getLineAmount() == null && line.getUnitPrice() != null)
            {
                line.setLineAmount(line.getUnitPrice().multiply(line.getQuantity()));
            }
            line.setCreateBy(SecurityUtils.getUsername());
            line.setCreateTime(DateUtils.getNowDate());
        }
        resolveLinesRoute(order, lines);
        for (SalOrderLine line : lines)
        {
            salOrderLineMapper.insertSalOrderLine(line);
        }
    }

    /**
     * 批量解析/校验全部明细行路线: 未手选的走一次 resolveBatch, 手选的一次 IN 拉绑定,
     * 外发节点与路线名快照同样批量预取, 全程无逐行查询。
     */
    private void resolveLinesRoute(SalOrder order, List<SalOrderLine> lines)
    {
        ensureLineRouteBindings(lines);
        Map<Long, ProRouteProduct> manualBindings = loadManualBindings(lines);
        Map<Long, RouteResolveResult> autoResults = resolveAutoLines(order, lines);
        Set<Long> outsourceRoutes = YES.equals(order.getOutsourceFlag())
                ? outsourceNodeRoutes(manualBindings.values()) : Set.of();
        Map<Long, ProRoute> routeMap = loadRouteSnapshots(lines, manualBindings, autoResults);

        for (SalOrderLine line : lines)
        {
            Long routeId = assignLineRoute(order, line, manualBindings, autoResults, outsourceRoutes);
            ProRoute route = routeId == null ? null : routeMap.get(routeId);
            if (route != null)
            {
                line.setRouteCode(route.getRouteCode());
                line.setRouteName(route.getRouteName());
            }
        }
    }

    /**
     * 明细行展示全部工艺路线后，所选路线可能尚未与该产品绑定：
     * 前端以负 recordId 作为临时选项，保存前统一转换为真实绑定（已有则复用，无则新建），
     * 避免临时负数落库导致转工单时「路线不属于该产品」。
     */
    private void ensureLineRouteBindings(List<SalOrderLine> lines)
    {
        for (SalOrderLine line : lines)
        {
            Long temp = line.getRouteProductId();
            if (temp == null || temp >= 0) continue;
            if (line.getProductId() == null)
            {
                line.setRouteProductId(null);
                continue;
            }
            Long routeId = -temp;
            ProRouteProduct query = new ProRouteProduct();
            query.setRouteId(routeId);
            query.setItemId(line.getProductId());
            List<ProRouteProduct> exists = proRouteProductMapper.selectProRouteProductList(query);
            if (exists != null && !exists.isEmpty())
            {
                line.setRouteProductId(exists.get(0).getRecordId());
                continue;
            }
            ProRouteProduct binding = new ProRouteProduct();
            binding.setRouteId(routeId);
            binding.setItemId(line.getProductId());
            binding.setItemCode(line.getProductCode());
            binding.setItemName(StringUtils.isNotEmpty(line.getMesProductName())
                    ? line.getMesProductName() : line.getProductName());
            binding.setSpecification(line.getProductSpc());
            binding.setUnitOfMeasure(line.getUnitOfMeasure());
            binding.setUnitName(line.getUnitName());
            fillBindingFromItem(binding);
            binding.setIsDefault(NO);
            proRouteProductMapper.insertProRouteProduct(binding);
            line.setRouteProductId(binding.getRecordId());
        }
    }

    /** 明细行缺少编码/名称/单位时用物料主数据兜底（单位列非空且无默认值） */
    private void fillBindingFromItem(ProRouteProduct binding)
    {
        if (StringUtils.isNotEmpty(binding.getUnitOfMeasure()) && StringUtils.isNotEmpty(binding.getItemCode()))
        {
            return;
        }
        MdItem item = mdItemMapper.selectMdItemById(binding.getItemId());
        if (item == null) return;
        if (StringUtils.isEmpty(binding.getItemCode())) binding.setItemCode(item.getItemCode());
        if (StringUtils.isEmpty(binding.getItemName())) binding.setItemName(item.getItemName());
        if (StringUtils.isEmpty(binding.getUnitOfMeasure())) binding.setUnitOfMeasure(item.getUnitOfMeasure());
        if (StringUtils.isEmpty(binding.getUnitName())) binding.setUnitName(item.getUnitName());
    }

    private Map<Long, ProRouteProduct> loadManualBindings(List<SalOrderLine> lines)
    {
        Set<Long> recordIds = lines.stream().map(SalOrderLine::getRouteProductId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (recordIds.isEmpty()) return Map.of();
        return proRouteProductMapper.selectByRecordIds(recordIds).stream()
                .collect(Collectors.toMap(ProRouteProduct::getRecordId, b -> b, (a, b) -> a));
    }

    private Map<Long, RouteResolveResult> resolveAutoLines(SalOrder order, List<SalOrderLine> lines)
    {
        List<Long> itemIds = lines.stream()
                .filter(l -> l.getRouteProductId() == null)
                .map(SalOrderLine::getProductId).filter(Objects::nonNull).distinct().toList();
        if (itemIds.isEmpty()) return Map.of();
        return proRouteResolveService.resolveBatch(itemIds, order.getOrderType(),
                order.getOutsourceFlag(), order.getPackageFlag());
    }

    /** 含 is_outsource='1' 节点的路线ID集合（一次 IN 查询） */
    private Set<Long> outsourceNodeRoutes(java.util.Collection<ProRouteProduct> bindings)
    {
        Set<Long> routeIds = bindings.stream().map(ProRouteProduct::getRouteId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (routeIds.isEmpty()) return Set.of();
        return proRouteProcessMapper.selectByRouteIds(routeIds).stream()
                .filter(n -> OUTSOURCE_NODE.equals(n.getIsOutsource()))
                .map(ProRouteProcess::getRouteId).collect(Collectors.toSet());
    }

    private Map<Long, ProRoute> loadRouteSnapshots(List<SalOrderLine> lines,
            Map<Long, ProRouteProduct> manualBindings, Map<Long, RouteResolveResult> autoResults)
    {
        Set<Long> routeIds = new HashSet<>(manualBindings.values().stream()
                .map(ProRouteProduct::getRouteId).filter(Objects::nonNull).collect(Collectors.toSet()));
        autoResults.values().stream().filter(RouteResolveResult::isMatched)
                .map(RouteResolveResult::getRouteId).forEach(routeIds::add);
        if (routeIds.isEmpty()) return Map.of();
        return proRouteMapper.selectByRouteIds(routeIds).stream()
                .collect(Collectors.toMap(ProRoute::getRouteId, r -> r, (a, b) -> a));
    }

    /** 落定单行路线: 自动解析(阻断即抛)或手选归属/外发节点校验, 返回最终 routeId(无则 null) */
    private Long assignLineRoute(SalOrder order, SalOrderLine line,
            Map<Long, ProRouteProduct> manualBindings, Map<Long, RouteResolveResult> autoResults,
            Set<Long> outsourceRoutes)
    {
        if (line.getRouteProductId() == null)
        {
            // 外部系统下发且物料未映射时 productId 为空，无法解析路线（接单前需补物料主数据）
            if (line.getProductId() == null) return null;
            RouteResolveResult result = autoResults.get(line.getProductId());
            if (result != null && result.isHardBlocked()) throw new ServiceException(result.getMessage());
            if (result == null || !result.isMatched()) return null;
            line.setRouteProductId(result.getRouteProductId());
            return result.getRouteId();
        }
        ProRouteProduct binding = manualBindings.get(line.getRouteProductId());
        if (binding == null || !Objects.equals(binding.getItemId(), line.getProductId()))
        {
            throw new ServiceException("明细行选择的工艺路线不属于该产品: " + line.getProductName());
        }
        if (YES.equals(order.getOutsourceFlag()) && !outsourceRoutes.contains(binding.getRouteId()))
        {
            throw new ServiceException("订单标记外发，但所选路线不含外发工序: " + line.getProductName());
        }
        return binding.getRouteId();
    }

    private boolean routeHasOutsourceNode(Long routeId)
    {
        List<ProRouteProcess> nodes = proRouteProcessMapper.selectProRouteProcessByRouteId(routeId);
        return nodes != null && nodes.stream().anyMatch(n -> OUTSOURCE_NODE.equals(n.getIsOutsource()));
    }

    private void fillConvertible(SalOrderLine line)
    {
        BigDecimal produced = salOrderLineMapper.sumProducedQtyByLineId(line.getLineId());
        if (produced == null) produced = BigDecimal.ZERO;
        line.setQuantityProduced(produced);
        BigDecimal qty = line.getQuantity() == null ? BigDecimal.ZERO : line.getQuantity();
        line.setQuantityConvertible(qty.subtract(produced));
    }

    /**
     * 头维度归一化：null 给默认值；订单类型必须是 5 值枚举之一；两标志只接受 Y/N。
     * 不信任前端值域，防止 "y"/"YES" 之类绕过 "Y".equals 外发硬阻断。
     */
    private void normalizeOrderDimensions(SalOrder order)
    {
        String type = order.getOrderType();
        if (type == null)
        {
            order.setOrderType(SalOrderType.STANDARD.getCode());
        }
        else if (SalOrderType.fromCode(type) == null)
        {
            throw new ServiceException("非法订单类型: " + type);
        }
        order.setOutsourceFlag(normalizeYn(order.getOutsourceFlag(), "是否外发"));
        order.setPackageFlag(normalizeYn(order.getPackageFlag(), "是否包装"));
    }

    private String normalizeYn(String value, String field)
    {
        if (value == null) return NO;
        if (YES.equals(value) || NO.equals(value)) return value;
        throw new ServiceException(field + "只接受 Y/N, 实际: " + value);
    }

    private void validateOrderCode(SalOrder order)
    {
        if (StringUtils.isEmpty(order.getOrderCode())) throw new ServiceException("销售订单号不能为空");
        if (checkOrderCodeUnique(order)) throw new ServiceException("销售订单号已存在:" + order.getOrderCode());
    }

    private void validateToWorkorder(SalOrderToWorkorderRequest req)
    {
        if (req.getLineId() == null) throw new ServiceException("明细行ID不能为空");
        if (req.getQuantity() == null || req.getQuantity().compareTo(BigDecimal.ZERO) <= 0)
            throw new ServiceException("转工单数量必须大于0");
        if (StringUtils.isEmpty(req.getWorkorderCode())) throw new ServiceException("工单编码不能为空");
    }

    private SalOrder mustExist(Long orderId)
    {
        SalOrder order = salOrderMapper.selectSalOrderByOrderId(orderId);
        if (order == null) throw new ServiceException("销售订单不存在");
        return order;
    }

    /** 改/删闸门：订单仅待接单/已确认可操作，但已派生工单（含未开工 PREPARE）时拒绝，避免行硬删使工单引用成孤儿+可转量重复占用 */
    private void assertNoDerivedWorkorder(Long orderId, String action)
    {
        List<SalOrderWorkorderCountRow> rows =
                salOrderMapper.selectWorkorderCountsByOrderIds(List.of(orderId));
        if (rows != null && rows.stream().anyMatch(r -> r.getWorkorderCount() != null && r.getWorkorderCount() > 0))
        {
            throw new ServiceException("订单已派生工单，不可" + action + "，如需调整请取消后重建");
        }
    }

    private int updateStatus(Long orderId, String status)
    {
        SalOrder update = new SalOrder();
        update.setOrderId(orderId);
        update.setStatus(status);
        update.setUpdateBy(SecurityUtils.getUsername());
        update.setUpdateTime(DateUtils.getNowDate());
        return salOrderMapper.updateSalOrder(update);
    }
}
