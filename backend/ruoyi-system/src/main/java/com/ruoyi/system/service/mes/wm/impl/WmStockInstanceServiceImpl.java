package com.ruoyi.system.service.mes.wm.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;
import com.ruoyi.system.domain.mes.wm.WmMaterialStock;
import com.ruoyi.system.domain.mes.wm.WmStockInstance;
import com.ruoyi.system.domain.mes.wm.WmTransaction;
import com.ruoyi.system.mapper.mes.wm.WmMaterialStockMapper;
import com.ruoyi.system.mapper.mes.wm.WmStockInstanceMapper;
import com.ruoyi.system.mapper.mes.wm.WmTransactionMapper;
import com.ruoyi.system.service.mes.md.IMdItemBatchConfigService;
import com.ruoyi.system.service.mes.wm.IWmStockInstanceService;

/**
 * 库存实物实例服务实现
 *
 * @author qixiaoxia
 * @date 2026-11-27
 */
@Service
public class WmStockInstanceServiceImpl implements IWmStockInstanceService
{
    private static final String STATUS_CONSUMED = "CONSUMED";
    private static final String STATUS_PARTIAL = "PARTIAL";
    private static final String STATUS_IN_STOCK = "IN_STOCK";
    /** 自动实例编号的时间段格式：物料编码-yyyyMMddHHmmss-序号 */
    private static final String CODE_TIME_PATTERN = "yyyyMMddHHmmss";
    /** 实例变更引起的库存调整流水：来源类型与事务类型 */
    private static final String ADJUST_SOURCE_DOC_TYPE = "wm_stock_instance";
    private static final String ADJUST_TRANSACTION_TYPE = "ADJUST";
    /** 实例模式：不建实例（这类物料不参与按实例校正库存） */
    private static final String INSTANCE_MODE_NONE = "0";

    @Autowired
    private WmStockInstanceMapper wmStockInstanceMapper;

    @Autowired
    private WmMaterialStockMapper wmMaterialStockMapper;

    @Autowired
    private WmTransactionMapper wmTransactionMapper;

    @Autowired
    private IMdItemBatchConfigService mdItemBatchConfigService;

    @Override
    public List<WmStockInstance> selectWmStockInstanceList(WmStockInstance entity) {
        return wmStockInstanceMapper.selectWmStockInstanceList(entity);
    }

    @Override
    public List<WmStockInstance> selectWmStockInstanceAll() {
        return wmStockInstanceMapper.selectWmStockInstanceAll();
    }

    @Override
    public WmStockInstance selectWmStockInstanceById(Long instanceId) {
        return wmStockInstanceMapper.selectWmStockInstanceById(instanceId);
    }

    @Override
    public WmStockInstance scanByInstanceCode(String instanceCode) {
        String code = instanceCode == null ? "" : instanceCode.trim();
        WmStockInstance instance = wmStockInstanceMapper.selectWmStockInstanceByCode(code);
        if (instance == null) {
            throw new ServiceException("未找到实物实例：" + code);
        }
        return instance;
    }

    @Override
    public List<WmStockInstance> selectActiveByStockId(Long materialStockId) {
        if (materialStockId == null) {
            return List.of();
        }
        return wmStockInstanceMapper.selectActiveByStockId(materialStockId);
    }

    @Override
    public int countActiveByStockId(Long materialStockId) {
        if (materialStockId == null) {
            return 0;
        }
        return wmStockInstanceMapper.countActiveByStockId(materialStockId);
    }

    @Override
    public List<WmStockInstance> selectAvailableInstances(WmStockInstance query) {
        if (query == null || query.getItemId() == null) {
            return List.of();
        }
        return wmStockInstanceMapper.selectAvailableInstances(query);
    }

    @Override
    public BigDecimal sumRemainingByStockId(Long materialStockId) {
        if (materialStockId == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = wmStockInstanceMapper.sumRemainingByStockId(materialStockId);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    @Override
    @Transactional
    public int insertWmStockInstance(WmStockInstance entity) {
        entity.setCreateTime(DateUtils.getNowDate());
        return wmStockInstanceMapper.insertWmStockInstance(entity);
    }

    @Override
    @Transactional
    public List<WmStockInstance> createInstancesForStock(Long materialStockId, WmStockInstance template,
                                                         List<WmStockInstance> instances) {
        if (materialStockId == null || instances == null || instances.isEmpty()) {
            return List.of();
        }
        String timePart = new SimpleDateFormat(CODE_TIME_PATTERN).format(new Date());
        List<WmStockInstance> saved = new ArrayList<>(instances.size());
        int seq = 1;
        for (WmStockInstance row : instances) {
            BigDecimal qty = row.getOriginalQuantity() != null
                    ? row.getOriginalQuantity() : row.getRemainingQuantity();
            if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            WmStockInstance inst = mergeInstance(template, row, materialStockId, qty);
            inst.setInstanceCode(resolveInstanceCode(inst.getInstanceCode(), template, timePart, seq));
            inst.setCreateTime(DateUtils.getNowDate());
            wmStockInstanceMapper.insertWmStockInstance(inst);
            saved.add(inst);
            seq++;
        }
        return saved;
    }

    /** 模板字段（物料/批次/仓库/供应商）+ 本件字段（编号/数量/扩展属性）合成一条实例 */
    private WmStockInstance mergeInstance(WmStockInstance template, WmStockInstance row,
                                          Long materialStockId, BigDecimal qty) {
        WmStockInstance inst = new WmStockInstance();
        inst.setInstanceCode(row.getInstanceCode());
        inst.setInstanceType(isBlank(row.getInstanceType()) ? template.getInstanceType() : row.getInstanceType());
        inst.setItemId(template.getItemId());
        inst.setItemCode(template.getItemCode());
        inst.setItemName(template.getItemName());
        inst.setSpecification(template.getSpecification());
        inst.setBatchId(template.getBatchId());
        inst.setBatchCode(template.getBatchCode());
        inst.setVendorId(template.getVendorId());
        inst.setVendorCode(template.getVendorCode());
        inst.setVendorName(template.getVendorName());
        inst.setUsageDesc(template.getUsageDesc());
        inst.setVendorInstanceNo(isBlank(row.getVendorInstanceNo()) ? null : row.getVendorInstanceNo());
        inst.setParentInstanceId(row.getParentInstanceId());
        inst.setOriginalQuantity(qty);
        inst.setRemainingQuantity(qty);
        inst.setQuantityUom(template.getQuantityUom());
        inst.setWarehouseId(template.getWarehouseId());
        inst.setWarehouseCode(template.getWarehouseCode());
        inst.setWarehouseName(template.getWarehouseName());
        inst.setLocationId(template.getLocationId());
        inst.setAreaId(template.getAreaId());
        inst.setMaterialStockId(materialStockId);
        inst.setStatus(STATUS_IN_STOCK);
        inst.setExtAttrs(row.getExtAttrs());
        inst.setRemark(row.getRemark());
        inst.setCreateBy(currentUsername());
        return inst;
    }

    /** 手填编号查重后沿用；留空按「物料编码-时间戳-序号」生成，重号顺延 */
    private String resolveInstanceCode(String rawCode, WmStockInstance template, String timePart, int seq) {
        String code = rawCode == null ? "" : rawCode.trim();
        if (!code.isEmpty()) {
            if (wmStockInstanceMapper.selectWmStockInstanceByCode(code) != null) {
                throw new ServiceException("实例编号[" + code + "]已存在，请更换");
            }
            return code;
        }
        String prefix = isBlank(template.getItemCode()) ? "INST" : template.getItemCode().trim();
        for (int i = seq; i < seq + 100; i++) {
            String candidate = prefix + "-" + timePart + "-" + String.format("%03d", i);
            if (wmStockInstanceMapper.selectWmStockInstanceByCode(candidate) == null) {
                return candidate;
            }
        }
        throw new ServiceException("实例编号自动生成失败，请稍后重试");
    }

    private boolean isBlank(String v) {
        return v == null || v.trim().isEmpty();
    }

    @Override
    @Transactional
    public int updateWmStockInstance(WmStockInstance entity) {
        WmStockInstance before = entity.getInstanceId() == null ? null
                : wmStockInstanceMapper.selectWmStockInstanceById(entity.getInstanceId());
        entity.setUpdateTime(DateUtils.getNowDate());
        int rows = wmStockInstanceMapper.updateWmStockInstance(entity);
        if (rows <= 0) {
            return rows;
        }
        // 实例可能换了所属库存（分切子件收货时回填 materialStockId），前后两个桶都要校正
        Set<Long> stockIds = new LinkedHashSet<>();
        if (before != null && before.getMaterialStockId() != null) {
            stockIds.add(before.getMaterialStockId());
        }
        if (entity.getMaterialStockId() != null) {
            stockIds.add(entity.getMaterialStockId());
        }
        String code = entity.getInstanceCode() != null ? entity.getInstanceCode()
                : (before == null ? null : before.getInstanceCode());
        for (Long stockId : stockIds) {
            syncStockWithInstances(stockId, "实例数量修改", entity.getInstanceId(), code);
        }
        return rows;
    }

    @Override
    @Transactional
    public int deleteWmStockInstanceById(Long instanceId) {
        return deleteWmStockInstanceByIds(new Long[] { instanceId });
    }

    @Override
    @Transactional
    public int deleteWmStockInstanceByIds(Long[] instanceIds) {
        if (instanceIds == null || instanceIds.length == 0) {
            return 0;
        }
        Set<Long> stockIds = new LinkedHashSet<>();
        String lastCode = null;
        for (Long id : instanceIds) {
            WmStockInstance inst = wmStockInstanceMapper.selectWmStockInstanceById(id);
            if (inst == null) {
                continue;
            }
            if (inst.getMaterialStockId() != null) {
                stockIds.add(inst.getMaterialStockId());
            }
            lastCode = inst.getInstanceCode();
        }
        int rows = wmStockInstanceMapper.deleteWmStockInstanceByIds(instanceIds);
        for (Long stockId : stockIds) {
            syncStockWithInstances(stockId, "删除实物实例", null, lastCode);
        }
        return rows;
    }

    @Override
    @Transactional
    public void applyStockInstanceEdits(Long materialStockId, WmStockInstance template,
                                        List<WmStockInstance> instances) {
        if (materialStockId == null) {
            throw new ServiceException("库存记录不存在");
        }
        Map<Long, WmStockInstance> existing = new LinkedHashMap<>();
        for (WmStockInstance inst : wmStockInstanceMapper.selectActiveByStockId(materialStockId)) {
            existing.put(inst.getInstanceId(), inst);
        }
        Set<Long> kept = new HashSet<>();
        for (WmStockInstance row : instances == null ? List.<WmStockInstance>of() : instances) {
            BigDecimal qty = editedQuantity(row);
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                continue;   // 数量清 0 / 空行：视为删除该件
            }
            if (row.getInstanceId() == null) {
                createInstancesForStock(materialStockId, template, List.of(row));
                continue;
            }
            WmStockInstance old = existing.get(row.getInstanceId());
            if (old == null) {
                continue;   // 不属于该库存桶，或已用完不在在库清单，忽略
            }
            updateInstanceQuantity(old, row, qty);
            kept.add(old.getInstanceId());
        }
        List<Long> removed = new ArrayList<>();
        for (Long id : existing.keySet()) {
            if (!kept.contains(id)) {
                removed.add(id);
            }
        }
        if (!removed.isEmpty()) {
            wmStockInstanceMapper.deleteWmStockInstanceByIds(removed.toArray(new Long[0]));
        }
        // 统一按「剩余合计」校正库存桶，只写一笔调整流水
        syncStockWithInstances(materialStockId, "手工编辑库存实例", null, null);
    }

    /** 编辑清单里代表现有库存量的字段：优先 remaining，其次 original */
    private BigDecimal editedQuantity(WmStockInstance row) {
        if (row == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal qty = row.getRemainingQuantity() != null
                ? row.getRemainingQuantity() : row.getOriginalQuantity();
        return nvl(qty);
    }

    /** 改单件：编号变更要查重，原始数量只增不减，状态按剩余量推导 */
    private void updateInstanceQuantity(WmStockInstance old, WmStockInstance row, BigDecimal qty) {
        WmStockInstance patch = new WmStockInstance();
        patch.setInstanceId(old.getInstanceId());
        String code = row.getInstanceCode() == null ? "" : row.getInstanceCode().trim();
        if (!code.isEmpty() && !code.equals(old.getInstanceCode())) {
            if (wmStockInstanceMapper.selectWmStockInstanceByCode(code) != null) {
                throw new ServiceException("实例编号[" + code + "]已存在，请更换");
            }
            patch.setInstanceCode(code);
        }
        BigDecimal original = old.getOriginalQuantity() == null ? qty : old.getOriginalQuantity();
        patch.setOriginalQuantity(qty.compareTo(original) > 0 ? qty : original);
        patch.setRemainingQuantity(qty);
        patch.setStatus(deriveStatus(qty, patch.getOriginalQuantity()));
        patch.setUpdateBy(currentUsername());
        patch.setUpdateTime(DateUtils.getNowDate());
        wmStockInstanceMapper.updateWmStockInstance(patch);
    }

    /**
     * 按「实例剩余合计」校正库存桶数量（改数量 / 删实例后调用）。
     * 用合计对齐而不是按差额累加，避免多次操作后误差累积；差额写一笔 ADJUST 流水，
     * 最后把辅助数量刷成在库件数。只对实例管理物料生效，孤立实例（无桶）直接跳过。
     */
    @Transactional
    public void syncStockWithInstances(Long materialStockId, String remark, Long instanceId, String instanceCode) {
        if (materialStockId == null) {
            return;
        }
        WmMaterialStock stock = wmMaterialStockMapper.selectMaterialStockForUpdateById(materialStockId);
        if (stock == null || isInstanceModeNone(stock.getItemId())) {
            return;
        }
        BigDecimal sum = nvl(wmStockInstanceMapper.sumRemainingByStockId(materialStockId));
        BigDecimal before = nvl(stock.getQuantityOnhand());
        BigDecimal delta = sum.subtract(before);
        if (delta.compareTo(BigDecimal.ZERO) != 0) {
            BigDecimal after = before.add(delta).max(BigDecimal.ZERO);
            stock.setQuantityOnhand(after);
            stock.setQuantityAvailable(nvl(stock.getQuantityAvailable()).add(delta).max(BigDecimal.ZERO));
            // 件数交给 refreshAuxQuantity 统一刷新，这里不写旧值
            stock.setQuantityOnhand2(null);
            stock.setQuantityAvailable2(null);
            stock.setUpdateTime(DateUtils.getNowDate());
            wmMaterialStockMapper.updateWmMaterialStock(stock);
            writeAdjustTxn(stock, delta, before, after, instanceId, instanceCode, remark);
        }
        refreshAuxQuantity(materialStockId);
    }

    /** 辅助数量 = 在库实例数（remaining > 0 且未报废） */
    private void refreshAuxQuantity(Long materialStockId) {
        int count = wmStockInstanceMapper.countActiveByStockId(materialStockId);
        WmMaterialStock aux = new WmMaterialStock();
        aux.setMaterialStockId(materialStockId);
        aux.setQuantityOnhand2(BigDecimal.valueOf(count));
        aux.setQuantityAvailable2(BigDecimal.valueOf(count));
        aux.setUpdateTime(DateUtils.getNowDate());
        wmMaterialStockMapper.updateWmMaterialStock(aux);
    }

    /** 不建实例的物料，库存不按实例合计校正（避免历史脏实例把正常库存改坏） */
    private boolean isInstanceModeNone(Long itemId) {
        if (itemId == null) {
            return true;
        }
        MdItemBatchConfig config = mdItemBatchConfigService.selectMdItemBatchConfigByItemId(itemId);
        return config == null || config.getInstanceFlag() == null
                || INSTANCE_MODE_NONE.equals(config.getInstanceFlag());
    }

    /** 写实例调整流水（ADJUST）：quantity 为本次差额，带实例编号便于追溯 */
    private void writeAdjustTxn(WmMaterialStock stock, BigDecimal delta, BigDecimal before, BigDecimal after,
                                Long instanceId, String instanceCode, String remark) {
        WmTransaction txn = new WmTransaction();
        txn.setTransactionType(ADJUST_TRANSACTION_TYPE);
        txn.setSourceDocType(ADJUST_SOURCE_DOC_TYPE);
        txn.setSourceDocId(System.currentTimeMillis());
        txn.setSourceDocCode(instanceCode != null ? instanceCode : stock.getItemCode());
        txn.setMaterialStockId(stock.getMaterialStockId());
        txn.setItemId(stock.getItemId());
        txn.setItemCode(stock.getItemCode());
        txn.setItemName(stock.getItemName());
        txn.setSpecification(stock.getSpecification());
        txn.setUnitOfMeasure(stock.getUnitOfMeasure());
        txn.setUnitName(stock.getUnitName());
        txn.setQuantity(delta);
        txn.setUnit2(stock.getUnit2());
        txn.setUnit2Name(stock.getUnit2Name());
        txn.setBatchId(stock.getBatchId());
        txn.setBatchCode(stock.getBatchCode());
        txn.setWarehouseId(stock.getWarehouseId());
        txn.setWarehouseCode(stock.getWarehouseCode());
        txn.setWarehouseName(stock.getWarehouseName());
        txn.setLocationId(stock.getLocationId());
        txn.setAreaId(stock.getAreaId());
        txn.setBeforeQuantity(before);
        txn.setAfterQuantity(after);
        txn.setInstanceId(instanceId);
        txn.setInstanceCode(instanceCode);
        txn.setOperationSource("MANUAL");
        txn.setTransactionTime(DateUtils.getNowDate());
        txn.setRemark(remark);
        txn.setCreateBy(currentUsername());
        txn.setCreateTime(DateUtils.getNowDate());
        wmTransactionMapper.insertWmTransaction(txn);
    }

    @Override
    @Transactional
    public WmStockInstance adjustRemaining(Long instanceId, BigDecimal delta,
                                           Long lastIssueId, Long lastWorkorderId, String lastWorkorderCode) {
        if (instanceId == null || delta == null || delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new ServiceException("实例调整参数不完整");
        }
        WmStockInstance locked = wmStockInstanceMapper.selectWmStockInstanceForUpdate(instanceId);
        if (locked == null) {
            throw new ServiceException("实物实例不存在：" + instanceId);
        }
        BigDecimal result = nvl(locked.getRemainingQuantity()).add(delta);
        if (result.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("实例[" + locked.getInstanceCode() + "]剩余量不足，当前剩余："
                    + locked.getRemainingQuantity() + "，本次变动：" + delta);
        }
        String status = deriveStatus(result, locked.getOriginalQuantity());
        String operator = currentUsername();
        Date now = DateUtils.getNowDate();
        int rows = wmStockInstanceMapper.adjustRemaining(instanceId, delta, status,
                lastIssueId, lastWorkorderId, lastWorkorderCode, operator, now);
        if (rows <= 0) {
            throw new ServiceException("实例[" + locked.getInstanceCode() + "]剩余量不足，请刷新后重试");
        }
        locked.setRemainingQuantity(result);
        locked.setStatus(status);
        locked.setLastIssueId(lastIssueId != null ? lastIssueId : locked.getLastIssueId());
        locked.setLastWorkorderId(lastWorkorderId != null ? lastWorkorderId : locked.getLastWorkorderId());
        locked.setLastWorkorderCode(lastWorkorderCode != null ? lastWorkorderCode : locked.getLastWorkorderCode());
        return locked;
    }

    /** 剩余量推导状态：0=CONSUMED，小于原始量=PARTIAL，否则=IN_STOCK */
    private String deriveStatus(BigDecimal remaining, BigDecimal original) {
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            return STATUS_CONSUMED;
        }
        BigDecimal base = original == null ? remaining : original;
        return remaining.compareTo(base) < 0 ? STATUS_PARTIAL : STATUS_IN_STOCK;
    }

    private BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private String currentUsername() {
        try {
            String username = SecurityUtils.getUsername();
            return username == null || username.isEmpty() ? "system" : username;
        } catch (Exception e) {
            return "system";
        }
    }
}
