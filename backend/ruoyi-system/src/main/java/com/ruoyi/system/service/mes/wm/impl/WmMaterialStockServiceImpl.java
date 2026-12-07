package com.ruoyi.system.service.mes.wm.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;
import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.domain.mes.wm.WmMaterialStock;
import com.ruoyi.system.domain.mes.wm.WmStockInstance;
import com.ruoyi.system.domain.mes.wm.WmTransaction;
import com.ruoyi.system.mapper.mes.wm.WmMaterialStockMapper;
import com.ruoyi.system.mapper.mes.wm.WmTransactionMapper;
import com.ruoyi.system.service.mes.md.IMdItemBatchConfigService;
import com.ruoyi.system.service.mes.md.IMdItemTypeService;
import com.ruoyi.system.service.mes.wm.IWmMaterialStockService;
import com.ruoyi.system.service.mes.wm.IWmStockInstanceService;
import com.ruoyi.system.service.mes.wm.IWmTransactionService;

@Service
public class WmMaterialStockServiceImpl implements IWmMaterialStockService
{
    private static final Logger log = LoggerFactory.getLogger(WmMaterialStockServiceImpl.class);

    /** 库存手工维护的来源单类型 */
    private static final String SOURCE_DOC_TYPE = "wm_material_stock";

    /** 手工新增流水单号序号（同一秒内多次新增时保证单号不同） */
    private static final AtomicInteger MANUAL_SEQ = new AtomicInteger();

    private static final String CODE_TIME_PATTERN = "yyyyMMddHHmmss";

    /** 实例模式：不建实例（只记总量） */
    private static final String MODE_NONE = "0";
    /** 实例模式：强制逐件（必须录 N 件） */
    private static final String MODE_MANUAL = "1";
    /** 实例模式：自动单实例（允许逐件，未录件时按总量生成 1 件） */
    private static final String MODE_AUTO = "2";

    @Autowired
    private WmMaterialStockMapper wmMaterialStockMapper;

    @Autowired
    private WmTransactionMapper wmTransactionMapper;

    @Autowired
    private IWmTransactionService wmTransactionService;

    @Autowired
    private IWmStockInstanceService wmStockInstanceService;

    @Autowired
    private IMdItemBatchConfigService mdItemBatchConfigService;

    @Autowired
    private IMdItemTypeService mdItemTypeService;

    @Override
    public List<WmMaterialStock> selectWmMaterialStockList(WmMaterialStock entity) {
        List<WmMaterialStock> list = wmMaterialStockMapper.selectWmMaterialStockList(entity);
        fillAuxUnitFromTypeDefaults(list);
        return list;
    }

    /**
     * 库存快照缺辅助单位时，按物料分类（含父级继承）的默认辅助单位兜底展示。
     * <p>只影响本次查询返回的展示值，不回写物料或库存数据。
     */
    private void fillAuxUnitFromTypeDefaults(List<WmMaterialStock> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Map<Long, MdItemType> cache = new HashMap<>();
        for (WmMaterialStock stock : list) {
            if (stock == null || StringUtils.isNotEmpty(stock.getUnit2())) {
                continue;
            }
            Long typeId = stock.getItemTypeId();
            if (typeId == null || typeId <= 0) {
                continue;
            }
            MdItemType defaults = cache.get(typeId);
            if (defaults == null) {
                defaults = mdItemTypeService.selectEffUnitDefaults(typeId);
                cache.put(typeId, defaults);
            }
            if (defaults == null || StringUtils.isEmpty(defaults.getDefaultUnit2())) {
                continue;
            }
            stock.setUnit2(defaults.getDefaultUnit2());
            stock.setUnit2Name(StringUtils.isNotEmpty(defaults.getDefaultUnit2Name())
                ? defaults.getDefaultUnit2Name() : defaults.getDefaultUnit2());
            if (stock.getConversionRate() == null) {
                stock.setConversionRate(defaults.getDefaultConversionRate());
            }
        }
    }

    @Override
    public List<WmMaterialStock> selectWmMaterialStockAll() {
        return wmMaterialStockMapper.selectWmMaterialStockAll();
    }

    @Override
    public WmMaterialStock selectWmMaterialStockByMaterialStockId(Long materialStockId) {
        return wmMaterialStockMapper.selectWmMaterialStockByMaterialStockId(materialStockId);
    }

    @Override
    public int insertWmMaterialStock(WmMaterialStock entity) {
        return addStockEntry(entity);
    }

    /**
     * 新增库存统一入口：库存桶交给 processTransaction（锁 + 事务 + uk_stock 定位/累加）。
     * 不在此方法上加 @Transactional —— 保证「先锁后事务」，与库存事务服务的并发模型一致。
     */
    @Override
    public int addStockEntry(WmMaterialStock entity) {
        if (entity == null || entity.getItemId() == null) {
            throw new ServiceException("请先选择物料");
        }
        if (entity.getWarehouseId() == null) {
            throw new ServiceException("请选择入库仓库");
        }
        String instanceMode = resolveInstanceMode(entity.getItemId());
        List<WmStockInstance> instances = entity.getInstances();
        if (MODE_NONE.equals(instanceMode)) {
            if (instances != null && !instances.isEmpty()) {
                throw new ServiceException("物料未开启实物实例管理，不能按件录入；请先在「物料档案 - 基本信息 - 实物件管理」设置");
            }
        } else if (MODE_MANUAL.equals(instanceMode)) {
            assertInstances(instances);
        } else if (instances == null || instances.isEmpty()) {
            // 自动单实例：不强制逐件，按本次总量补一个实例，避免出现无法对应到件/卷的库存量
            instances = autoSingleInstance(nvl(entity.getQuantityOnhand()));
        }
        boolean instanceTracked = !MODE_NONE.equals(instanceMode);
        BigDecimal total = instanceTracked ? sumInstances(instances) : nvl(entity.getQuantityOnhand());
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("库存数量必须大于 0");
        }

        WmTransaction done = wmTransactionService.processTransaction(buildManualInTxn(entity, total));
        Long stockId = done.getMaterialStockId();
        if (stockId == null) {
            throw new ServiceException("库存写入失败，请重试");
        }
        if (instanceTracked) {
            try {
                wmStockInstanceService.createInstancesForStock(stockId, buildInstanceTemplate(entity), instances);
                wmTransactionService.refreshInstanceAuxQuantity(stockId);
            } catch (RuntimeException e) {
                // 建件失败时冲销已加上的库存量，避免账实不符
                rollbackManualIn(entity, stockId, total);
                throw e;
            }
        }
        applyStockExtras(stockId, entity);
        return 1;
    }

    /** 物料级实例模式（0 不建 / 1 强制逐件 / 2 自动单实例），未配置视为 0 */
    private String resolveInstanceMode(Long itemId) {
        MdItemBatchConfig config = mdItemBatchConfigService.selectMdItemBatchConfigByItemId(itemId);
        if (config == null || config.getInstanceFlag() == null || config.getInstanceFlag().isEmpty()) {
            return MODE_NONE;
        }
        return config.getInstanceFlag();
    }

    /** 自动单实例：整件语义，一个实例承载本次全部数量 */
    private List<WmStockInstance> autoSingleInstance(BigDecimal total) {
        WmStockInstance one = new WmStockInstance();
        one.setOriginalQuantity(total);
        one.setRemainingQuantity(total);
        return List.of(one);
    }

    /** 逐件录入非空、每件数量 > 0、手填编号不重复 */
    private void assertInstances(List<WmStockInstance> instances) {
        if (instances == null || instances.isEmpty()) {
            throw new ServiceException("该物料已开启强制逐件管理，请按卷/件录入至少一件");
        }
        Set<String> codes = new HashSet<>();
        for (WmStockInstance inst : instances) {
            if (instanceQty(inst).compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("每件数量必须大于 0");
            }
            String code = inst.getInstanceCode() == null ? "" : inst.getInstanceCode().trim();
            if (!code.isEmpty() && !codes.add(code)) {
                throw new ServiceException("实例编号[" + code + "]在本次录入中重复");
            }
        }
    }

    private BigDecimal sumInstances(List<WmStockInstance> instances) {
        BigDecimal total = BigDecimal.ZERO;
        for (WmStockInstance inst : instances) {
            total = total.add(instanceQty(inst));
        }
        return total;
    }

    private BigDecimal instanceQty(WmStockInstance inst) {
        return inst == null ? BigDecimal.ZERO
                : nvl(inst.getOriginalQuantity() != null ? inst.getOriginalQuantity() : inst.getRemainingQuantity());
    }

    /**
     * 构造手工入库事务。source_doc_id 用毫秒时间戳占位（该列 NOT NULL）：
     * 幂等判定还要求 source_line_id 相等，手工录入不填行号，因此不会被当成重复单据。
     * sourceDocCode 每次生成唯一单号，便于流水追溯。
     */
    private WmTransaction buildManualInTxn(WmMaterialStock stock, BigDecimal quantity) {
        WmTransaction tx = new WmTransaction();
        tx.setTransactionType("MANUAL_IN");
        tx.setSourceDocType(SOURCE_DOC_TYPE);
        tx.setSourceDocId(System.currentTimeMillis());
        tx.setSourceDocCode(manualDocCode());
        tx.setItemId(stock.getItemId());
        tx.setItemCode(stock.getItemCode());
        tx.setItemName(stock.getItemName());
        tx.setSpecification(stock.getSpecification());
        tx.setUnitOfMeasure(stock.getUnitOfMeasure());
        tx.setUnitName(stock.getUnitName());
        tx.setQuantity(quantity);
        tx.setBatchId(stock.getBatchId());
        tx.setBatchCode(stock.getBatchCode());
        tx.setWarehouseId(stock.getWarehouseId());
        tx.setWarehouseCode(stock.getWarehouseCode());
        tx.setWarehouseName(stock.getWarehouseName());
        tx.setLocationId(stock.getLocationId());
        tx.setAreaId(stock.getAreaId());
        tx.setVendorId(stock.getVendorId());
        tx.setUsageDesc(stock.getUsageDesc());
        tx.setClientId(stock.getClientId());
        tx.setTransactionTime(DateUtils.getNowDate());
        tx.setOperationSource("MANUAL");
        tx.setRemark("手工新增库存");
        return tx;
    }

    private String manualDocCode() {
        String ts = new SimpleDateFormat(CODE_TIME_PATTERN).format(new Date());
        return "MI" + ts + String.format("%04d", MANUAL_SEQ.incrementAndGet() % 10000);
    }

    /** 实例身份字段模板：物料 / 批次 / 供应商 / 仓库 / 库位 / 主单位 / 实例类型 */
    private WmStockInstance buildInstanceTemplate(WmMaterialStock stock) {
        WmStockInstance t = new WmStockInstance();
        t.setItemId(stock.getItemId());
        t.setItemCode(stock.getItemCode());
        t.setItemName(stock.getItemName());
        t.setSpecification(stock.getSpecification());
        t.setBatchId(stock.getBatchId());
        t.setBatchCode(stock.getBatchCode());
        t.setVendorId(stock.getVendorId());
        t.setVendorCode(stock.getVendorCode());
        t.setVendorName(stock.getVendorName());
        t.setUsageDesc(stock.getUsageDesc());
        t.setWarehouseId(stock.getWarehouseId());
        t.setWarehouseCode(stock.getWarehouseCode());
        t.setWarehouseName(stock.getWarehouseName());
        t.setLocationId(stock.getLocationId());
        t.setAreaId(stock.getAreaId());
        t.setQuantityUom(stock.getUnitOfMeasure());
        t.setInstanceType(stock.getUnit2());
        return t;
    }

    /** processTransaction 不携带展示类字段（客户/PO/备注/库区名等），写桶后单独回写；直接走 mapper 不产生流水 */
    private void applyStockExtras(Long stockId, WmMaterialStock entity) {
        WmMaterialStock patch = new WmMaterialStock();
        patch.setMaterialStockId(stockId);
        patch.setLocationCode(entity.getLocationCode());
        patch.setLocationName(entity.getLocationName());
        patch.setAreaCode(entity.getAreaCode());
        patch.setAreaName(entity.getAreaName());
        patch.setClientId(entity.getClientId());
        patch.setClientName(entity.getClientName());
        patch.setPoNo(entity.getPoNo());
        patch.setSourceOrderCode(entity.getSourceOrderCode());
        patch.setExpireDate(entity.getExpireDate());
        patch.setLotNumber(entity.getLotNumber());
        patch.setStocktakeDate(entity.getStocktakeDate());
        patch.setRemark(entity.getRemark());
        patch.setUpdateTime(DateUtils.getNowDate());
        wmMaterialStockMapper.updateWmMaterialStock(patch);
    }

    /** 建件失败后的补偿：按同口径写一笔负数入库，把库存桶数量退回 */
    private void rollbackManualIn(WmMaterialStock entity, Long stockId, BigDecimal total) {
        try {
            WmTransaction undo = buildManualInTxn(entity, total.negate());
            undo.setRemark("手工新增库存失败回滚");
            wmTransactionService.processTransaction(undo);
        } catch (RuntimeException ex) {
            log.error("手工新增库存回滚失败，materialStockId={}，数量={}", stockId, total, ex);
        }
    }

    @Override
    @Transactional
    public int updateWmMaterialStock(WmMaterialStock entity) {
        WmMaterialStock before = wmMaterialStockMapper
                .selectWmMaterialStockByMaterialStockId(entity.getMaterialStockId());
        if (before == null) {
            throw new ServiceException("库存记录不存在：" + entity.getMaterialStockId());
        }
        // 携带实例清单时，库存量由「各件剩余合计」决定：先同步实例并校正库存桶，再更新其它字段
        boolean hasInstances = entity.getInstances() != null && !entity.getInstances().isEmpty();
        boolean instanceEdit = entity.getInstances() != null
                && !MODE_NONE.equals(resolveInstanceMode(before.getItemId()));
        if (hasInstances && !instanceEdit)
        {
            throw new ServiceException("该物料未开启实物件管理，请先到「物料档案 - 基本信息 - 实物件管理」设置后再按件维护");
        }
        if (instanceEdit) {
            wmStockInstanceService.applyStockInstanceEdits(before.getMaterialStockId(),
                    buildInstanceTemplate(before), entity.getInstances());
            // 数量相关字段交给实例同步口径，避免前端传值把合计覆盖掉
            entity.setQuantityOnhand(null);
            entity.setQuantityAvailable(null);
            entity.setQuantityOnhand2(null);
            entity.setQuantityAvailable2(null);
        }
        entity.setUpdateTime(DateUtils.getNowDate());
        if (entity.getUpdateBy() == null) entity.setUpdateBy(SecurityUtils.getUsername());
        int rows = wmMaterialStockMapper.updateWmMaterialStock(entity);
        if (instanceEdit) {
            // 数量差额已由实例同步记 ADJUST 流水，不再重复记汇总流水
            return rows;
        }
        WmMaterialStock after = wmMaterialStockMapper
                .selectWmMaterialStockByMaterialStockId(entity.getMaterialStockId());
        WmMaterialStock snapshot = after == null ? merge(before, entity) : after;
        writeTxn(snapshot, "MANUAL_ADJUST", nvl(before.getQuantityOnhand()),
                nvl(snapshot.getQuantityOnhand()), "MANUAL", null, "手工编辑库存");
        return rows;
    }

    @Override
    @Transactional
    public int deleteWmMaterialStockByMaterialStockId(Long materialStockId) {
        WmMaterialStock before = wmMaterialStockMapper
                .selectWmMaterialStockByMaterialStockId(materialStockId);
        int rows = wmMaterialStockMapper.deleteWmMaterialStockByMaterialStockId(materialStockId);
        if (before != null)
        {
            writeTxn(before, "MANUAL_OUT", nvl(before.getQuantityOnhand()),
                    BigDecimal.ZERO, "MANUAL", null, "手工删除库存");
        }
        return rows;
    }

    @Override
    @Transactional
    public int deleteWmMaterialStockByMaterialStockIds(Long[] materialStockIds) {
        int rows = 0;
        for (Long id : materialStockIds)
        {
            rows += deleteWmMaterialStockByMaterialStockId(id);
        }
        return rows;
    }

    /** 查可用批次列表（发料弹窗批次下拉用）：NORMAL 质量、onhand>0，按入库时间升序 */
    @Override
    public List<WmMaterialStock> selectAvailableBatches(Long itemId, Long warehouseId) {
        return wmMaterialStockMapper.selectAvailableBatches(itemId, warehouseId, "NORMAL");
    }

    /** 批次码精确反查（扫码用）：同批次可分布在多仓/多库位，返回全部库存行 */
    @Override
    public List<WmMaterialStock> scanByBatchCode(String batchCode) {
        String code = batchCode == null ? "" : batchCode.trim();
        if (code.isEmpty()) {
            throw new ServiceException("批次码不能为空");
        }
        return wmMaterialStockMapper.selectWmMaterialStockByExactBatchCode(code);
    }

    /**
     * 写库存流水（手工新增/编辑/删除/导入共用）。
     * 数量 = 后值 - 前值；前值为空时按变动量记正数。
     */
    void writeTxn(WmMaterialStock stock, String type, BigDecimal before, BigDecimal after,
                  String source, String importBatchNo, String remark)
    {
        if (stock == null || stock.getMaterialStockId() == null) return;
        BigDecimal qty = after == null ? BigDecimal.ZERO
                : (before == null ? after : after.subtract(before));
        WmTransaction txn = new WmTransaction();
        txn.setTransactionType(type);
        txn.setSourceDocType(SOURCE_DOC_TYPE);
        txn.setSourceDocId(stock.getMaterialStockId());
        txn.setSourceDocCode(stock.getItemCode());
        txn.setMaterialStockId(stock.getMaterialStockId());
        txn.setItemId(stock.getItemId());
        txn.setItemCode(stock.getItemCode());
        txn.setItemName(stock.getItemName());
        txn.setSpecification(stock.getSpecification());
        txn.setUnitOfMeasure(stock.getUnitOfMeasure());
        txn.setUnitName(stock.getUnitName());
        txn.setQuantity(qty);
        txn.setUnit2(stock.getUnit2());
        txn.setUnit2Name(stock.getUnit2Name());
        txn.setQuantity2(stock.getQuantityOnhand2());
        txn.setBatchId(stock.getBatchId());
        txn.setBatchCode(stock.getBatchCode());
        txn.setWarehouseId(stock.getWarehouseId());
        txn.setWarehouseCode(stock.getWarehouseCode());
        txn.setWarehouseName(stock.getWarehouseName());
        txn.setLocationId(stock.getLocationId());
        txn.setAreaId(stock.getAreaId());
        txn.setBeforeQuantity(before);
        txn.setAfterQuantity(after);
        txn.setImportBatchNo(importBatchNo);
        txn.setOperationSource(source);
        txn.setTransactionTime(DateUtils.getNowDate());
        txn.setRemark(remark);
        txn.setCreateBy(SecurityUtils.getUsername());
        txn.setCreateTime(DateUtils.getNowDate());
        wmTransactionMapper.insertWmTransaction(txn);
    }

    private WmMaterialStock merge(WmMaterialStock before, WmMaterialStock patch)
    {
        if (patch.getQuantityOnhand() == null) patch.setQuantityOnhand(before.getQuantityOnhand());
        if (patch.getQuantityOnhand2() == null) patch.setQuantityOnhand2(before.getQuantityOnhand2());
        // 流水需要完整的物料/仓库信息，补全入参未携带的身份字段
        if (patch.getItemId() == null) patch.setItemId(before.getItemId());
        if (patch.getItemCode() == null) patch.setItemCode(before.getItemCode());
        if (patch.getItemName() == null) patch.setItemName(before.getItemName());
        if (patch.getSpecification() == null) patch.setSpecification(before.getSpecification());
        if (patch.getUnitOfMeasure() == null) patch.setUnitOfMeasure(before.getUnitOfMeasure());
        if (patch.getUnitName() == null) patch.setUnitName(before.getUnitName());
        if (patch.getUnit2() == null) patch.setUnit2(before.getUnit2());
        if (patch.getUnit2Name() == null) patch.setUnit2Name(before.getUnit2Name());
        if (patch.getWarehouseId() == null) patch.setWarehouseId(before.getWarehouseId());
        if (patch.getWarehouseCode() == null) patch.setWarehouseCode(before.getWarehouseCode());
        if (patch.getWarehouseName() == null) patch.setWarehouseName(before.getWarehouseName());
        if (patch.getBatchId() == null) patch.setBatchId(before.getBatchId());
        if (patch.getBatchCode() == null) patch.setBatchCode(before.getBatchCode());
        if (patch.getLocationId() == null) patch.setLocationId(before.getLocationId());
        if (patch.getAreaId() == null) patch.setAreaId(before.getAreaId());
        return patch;
    }

    private BigDecimal nvl(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
