package com.ruoyi.system.service.mes.wm.impl;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.ruoyi.system.domain.mes.md.MdItem;
import com.ruoyi.system.domain.mes.md.MdItemBatchConfig;
import com.ruoyi.system.domain.mes.wm.WmOutsourceOrder;
import com.ruoyi.system.domain.mes.wm.WmOutsourceRecptLine;
import com.ruoyi.system.domain.mes.wm.WmStockInstance;
import com.ruoyi.system.domain.mes.wm.WmTransaction;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.service.mes.md.IMdItemBatchConfigService;
import com.ruoyi.system.service.mes.wm.IWmStockInstanceService;
import com.ruoyi.system.service.mes.wm.IWmTransactionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 外协收货：逐实物实例建档 + 辅助数量刷新单元测试。
 * 覆盖「主数量入库但辅助数量为 0、无实物件」的缺陷场景。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("外协收货实物实例建档")
class OutsourceRecptInstanceUnitTest {

    @Mock private IMdItemBatchConfigService mdItemBatchConfigService;
    @Mock private IWmStockInstanceService stockInstanceService;
    @Mock private IWmTransactionService transactionService;
    @Mock private MdItemMapper mdItemMapper;
    @InjectMocks private OutsourceServiceImpl service;

    private void invokeCreate(WmOutsourceOrder order, List<WmOutsourceRecptLine> lines,
                              Map<Long, WmTransaction> txByLine) throws Exception {
        Method m = OutsourceServiceImpl.class.getDeclaredMethod("createRecptInstances",
                WmOutsourceOrder.class, List.class, Map.class);
        m.setAccessible(true);
        m.invoke(service, order, lines, txByLine);
    }

    private WmOutsourceOrder order() {
        WmOutsourceOrder order = new WmOutsourceOrder();
        order.setOrderId(9L);
        order.setOrderCode("OS20261209013");
        order.setVendorId(205L);
        order.setVendorCode("V205");
        order.setVendorName("德欣");
        return order;
    }

    private WmOutsourceRecptLine line(Long lineId, String qty) {
        WmOutsourceRecptLine line = new WmOutsourceRecptLine();
        line.setLineId(lineId);
        line.setItemId(332L);
        line.setItemCode("RAW-PAPER-XBZ-120");
        line.setItemName("120克箱板纸");
        line.setQuantity(new BigDecimal(qty));
        line.setUnitOfMeasure("KG");
        line.setBatchId(7L);
        line.setBatchCode("B7");
        line.setWarehouseId(200L);
        line.setWarehouseCode("W200");
        line.setWarehouseName("原料仓");
        return line;
    }

    private MdItemBatchConfig config(String flag) {
        MdItemBatchConfig config = new MdItemBatchConfig();
        config.setInstanceFlag(flag);
        return config;
    }

    private Map<Long, WmTransaction> txMap(Long lineId, Long stockId) {
        WmTransaction tx = new WmTransaction();
        tx.setMaterialStockId(stockId);
        Map<Long, WmTransaction> map = new HashMap<>();
        map.put(lineId, tx);
        return map;
    }

    @Test
    @DisplayName("强制逐件物料收货：按收货行建 1 件并刷新辅助数量")
    void should_createOneInstanceForTrackedItem() throws Exception {
        when(mdItemBatchConfigService.selectMdItemBatchConfigByItemId(332L)).thenReturn(config("1"));
        when(stockInstanceService.countActiveByStockId(751L)).thenReturn(0);
        MdItem item = new MdItem();
        item.setItemId(332L);
        item.setUnit2("ROLL");
        item.setItemTypeId(235L);
        when(mdItemMapper.selectMdItemById(332L)).thenReturn(item);

        invokeCreate(order(), List.of(line(11L, "1.0000")), txMap(11L, 751L));

        ArgumentCaptor<WmStockInstance> template = ArgumentCaptor.forClass(WmStockInstance.class);
        ArgumentCaptor<List<WmStockInstance>> rows = ArgumentCaptor.forClass(List.class);
        verify(stockInstanceService).createInstancesForStock(eq(751L), template.capture(), rows.capture());
        assertThat(template.getValue().getInstanceType()).isEqualTo("ROLL");
        assertThat(template.getValue().getWarehouseId()).isEqualTo(200L);
        assertThat(template.getValue().getVendorId()).isEqualTo(205L);
        assertThat(rows.getValue()).hasSize(1);
        assertThat(rows.getValue().get(0).getOriginalQuantity()).isEqualByComparingTo("1.0000");
        verify(transactionService).refreshInstanceAuxQuantity(751L);
    }

    @Test
    @DisplayName("未开实例管理的物料：不建实例")
    void should_skipWhenInstanceModeNone() throws Exception {
        when(mdItemBatchConfigService.selectMdItemBatchConfigByItemId(332L)).thenReturn(config("0"));

        invokeCreate(order(), List.of(line(11L, "1.0000")), txMap(11L, 751L));

        verify(stockInstanceService, never()).createInstancesForStock(any(), any(), anyList());
        verify(transactionService, never()).refreshInstanceAuxQuantity(any());
    }

    @Test
    @DisplayName("分切子件（录结果已建档）：跳过，由分切策略回填库存桶")
    void should_skipSlittingChildInstance() throws Exception {
        WmOutsourceRecptLine child = line(11L, "1.0000");
        child.setSourceRefType("STOCK_INSTANCE");
        child.setSourceRefId(88L);

        invokeCreate(order(), List.of(child), txMap(11L, 751L));

        verify(stockInstanceService, never()).createInstancesForStock(any(), any(), anyList());
        verify(transactionService, never()).refreshInstanceAuxQuantity(any());
    }

    @Test
    @DisplayName("库存桶已有实例：只刷新辅助数量，不重复建档")
    void should_onlyRefreshWhenInstancesExist() throws Exception {
        when(mdItemBatchConfigService.selectMdItemBatchConfigByItemId(332L)).thenReturn(config("2"));
        when(stockInstanceService.countActiveByStockId(751L)).thenReturn(1);

        invokeCreate(order(), List.of(line(11L, "1.0000")), txMap(11L, 751L));

        verify(stockInstanceService, never()).createInstancesForStock(any(), any(), anyList());
        verify(transactionService).refreshInstanceAuxQuantity(751L);
    }
}
