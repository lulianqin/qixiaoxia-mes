package com.ruoyi.system.service.mes.wm;

import java.math.BigDecimal;
import java.util.List;
import com.ruoyi.system.domain.mes.wm.WmStockInstance;

/**
 * 库存实物实例服务（一卷 / 一根 / 一桶 …）
 *
 * @author qixiaoxia
 * @date 2026-11-27
 */
public interface IWmStockInstanceService
{
    public List<WmStockInstance> selectWmStockInstanceList(WmStockInstance entity);

    public List<WmStockInstance> selectWmStockInstanceAll();

    public WmStockInstance selectWmStockInstanceById(Long instanceId);

    /** 实例编号精确反查（扫码用），未找到抛业务异常 */
    public WmStockInstance scanByInstanceCode(String instanceCode);

    /** 按库存桶列出在库实例（库存现有量下钻） */
    public List<WmStockInstance> selectActiveByStockId(Long materialStockId);

    /** 按物料查可用实例（发料/退料选择：剩余量>0 且未报废） */
    public List<WmStockInstance> selectAvailableInstances(WmStockInstance query);

    /** 在库实例数（remaining > 0 且未报废） */
    public int countActiveByStockId(Long materialStockId);

    /** 实例剩余量合计（库存账对账用） */
    public BigDecimal sumRemainingByStockId(Long materialStockId);

    public int insertWmStockInstance(WmStockInstance entity);

    /**
     * 按实物实例批量建件（库存新增 / 期初建件共用）。
     * template 携带物料、批次、仓库、供应商等身份字段；每件各自数量写入 original/remaining。
     * instanceCode 为空时自动生成「物料编码-时间戳-序号」，重号自动顺延；手填编号重复则报错。
     * 调用方负责在写完后刷新库存桶辅助数量（= 在库件数）。
     *
     * @return 实际写入的实例（已回填 instanceId），跳过的无效行不返回
     */
    public List<WmStockInstance> createInstancesForStock(Long materialStockId, WmStockInstance template,
                                                         List<WmStockInstance> instances);

    public int updateWmStockInstance(WmStockInstance entity);

    /**
     * 按清单编辑某库存桶下的实物实例（库存现有量-编辑弹窗）。
     * 带 instanceId 的按剩余量更新（数量 0 或不在清单中的现有在库实例会被删除），
     * 不带 instanceId 的新增一件；最后按实例剩余合计校正库存桶数量与件数。
     *
     * @param template 新建件时使用的身份字段（物料/批次/仓库/供应商等），一般取库存记录
     */
    public void applyStockInstanceEdits(Long materialStockId, WmStockInstance template,
                                        List<WmStockInstance> instances);

    public int deleteWmStockInstanceById(Long instanceId);

    public int deleteWmStockInstanceByIds(Long[] instanceIds);

    /**
     * 增减实例剩余量。delta 为负表示领料出库，余额不足时抛 ServiceException。
     * 状态由剩余量自动推导：0=CONSUMED，小于原始量=PARTIAL，否则=IN_STOCK。
     */
    public WmStockInstance adjustRemaining(Long instanceId, BigDecimal delta,
                                           Long lastIssueId, Long lastWorkorderId, String lastWorkorderCode);
}
