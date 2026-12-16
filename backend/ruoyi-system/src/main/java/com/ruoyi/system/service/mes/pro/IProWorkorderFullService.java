package com.ruoyi.system.service.mes.pro;

import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.WorkorderFullDetailVO;
import com.ruoyi.system.domain.mes.pro.WorkorderFullSubmitVO;
import com.ruoyi.system.domain.mes.pro.WorkorderProcDocVO;
import com.ruoyi.system.domain.mes.pro.WorkorderPurDocVO;

/**
 * 生产工单开单页 Service（主工单 + 工艺路线 + 采购单/加工单 一次性保存）
 *
 * @author qixiaoxia
 * @date 2026-11-17
 */
public interface IProWorkorderFullService
{
    /** 新增工单并一次性生成采购单/加工单草稿 */
    ProWorkorder createFull(WorkorderFullSubmitVO body);

    /** 修改工单并重建采购单/加工单草稿 */
    ProWorkorder updateFull(Long workorderId, WorkorderFullSubmitVO body);

    /** 开单页回显：主工单 + BOM + 参数 + 工序快照 + 已生成单据 */
    WorkorderFullDetailVO getFullDetail(Long workorderId);

    /** 复制模板：以已有工单为模板，清空单号/状态/执行数据，返回可直接再次提交的开单数据 */
    WorkorderFullDetailVO getCopyTemplate(Long workorderId);

    /**
     * 工单看板：单独新增一张采购单草稿（不改工单/BOM/工序）
     *
     * @param workorderId 生产工单主键
     * @param doc         采购单单据（与开单页单据配置同结构）
     * @return 新建的采购单
     */
    com.ruoyi.system.domain.mes.pur.PurOrder createPurchaseDoc(Long workorderId, WorkorderPurDocVO doc);

    /**
     * 工单看板：单独新增一张加工单草稿（不改工单/BOM/工序）
     *
     * @param workorderId 生产工单主键
     * @param doc         加工单单据（与开单页单据配置同结构）
     * @return 新建的加工单
     */
    com.ruoyi.system.domain.mes.wm.WmOutsourceOrder createProcessDoc(Long workorderId, WorkorderProcDocVO doc);
}
