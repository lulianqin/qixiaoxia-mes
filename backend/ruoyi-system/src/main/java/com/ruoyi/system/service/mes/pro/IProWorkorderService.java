package com.ruoyi.system.service.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProOutsourceWorkorderInfoVO;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.pro.ProWorkorderBom;
import com.ruoyi.system.domain.mes.pro.ProWorkorderDetailVO;
import com.ruoyi.system.domain.mes.pro.ProWorkorderParam;

/**
 * 生产工单Service接口
 *
 * @author qixiaoxia
 * @date 2026-06-18
 */
public interface IProWorkorderService
{
    /**
     * 查询生产工单
     *
     * @param workorderId 生产工单主键
     * @return 生产工单
     */
    public ProWorkorder selectProWorkorderByWorkorderId(Long workorderId);

    /**
     * 查询生产工单列表
     *
     * @param proWorkorder 生产工单
     * @return 生产工单集合
     */
    public List<ProWorkorder> selectProWorkorderList(ProWorkorder proWorkorder);

    /**
     * 批量回填在制进度字段（完成率、当前工序、计划/预计完工时间、剩余工时、是否按期）。
     * 仅工单列表页 includeProgress=true 时调用，通过一次批量聚合查询填充，不影响列表主查询。
     *
     * @param list 已分页的工单列表
     */
    public void enrichProgress(List<ProWorkorder> list);

    /** 移动端首页：工单数量（按状态筛选，status 为空=全部） */
    public int countMobileWorkorders(String status);

    /** 移动端首页：待办任务数量（未完工任务数，按工单状态筛选） */
    public int countMobilePendingTasks(String status);

    /**
     * 查询所有生产工单
     *
     * @return 生产工单集合
     */
    public List<ProWorkorder> selectAll();

    /**
     * 根据工单编码查询工单
     */
    public ProWorkorder selectProWorkorderByWorkorderCode(String workorderCode);

    /**
     * 检查工单编码唯一性
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    public boolean checkWorkorderCodeUnique(ProWorkorder proWorkorder);

    /**
     * 新增生产工单
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    public int insertProWorkorder(ProWorkorder proWorkorder);

    /**
     * 修改生产工单
     *
     * @param proWorkorder 生产工单
     * @return 结果
     */
    public int updateProWorkorder(ProWorkorder proWorkorder);

    /** 生成生产流转单：自动带出订单/工单字段 + 生成 -sN 生产编号，人工补全字段覆盖 */
    public ProWorkorder generateFlowSheet(Long workorderId, ProWorkorder patch);

    /** 流转单只读补全：下单日期/订单数量/业务员取销售订单，不落库 */
    public ProWorkorder enrichFlowSheet(ProWorkorder workorder);

    /**
     * 批量删除生产工单
     *
     * @param workorderIds 需要删除的生产工单主键集合
     * @return 结果
     */
    public int deleteProWorkorderByWorkorderIds(Long[] workorderIds);

    /**
     * 删除生产工单信息
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    public int deleteProWorkorderByWorkorderId(Long workorderId);

    /**
     * 开工：PREPARE → PRODUCING
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    public int startProduction(Long workorderId);

    /**
     * 取消工单：PREPARE/PRODUCING → CANCEL
     *
     * @param workorderId 生产工单主键
     * @return 结果
     */
    public int cancelWorkorder(Long workorderId);

    /**
     * 取消工单并级联关闭其下加工单、取消采购单
     *
     * @param workorderId 生产工单主键
     * @param reason      取消原因（留痕）
     * @return 结果
     */
    public int cancelWorkorder(Long workorderId, String reason);

    /**
     * 物料齐套检查（实时计算，不持久化）
     * 读取工单 BOM → 实时查询 wm 库存 → 返回每行物料的供需情况
     *
     * @param workorderId 生产工单主键
     * @return 齐套检查结果列表
     */
    public List<java.util.Map<String, Object>> checkMaterialReadiness(Long workorderId);

    /**
     * 开工前检查 + 自动生成领料单 + 开工（事务性）
     * 四步：物料齐套检查 → 排产检查 → 按工序生成领料单 → 开工
     * 任一步骤失败则事务回滚，返回每步检查结果
     *
     * @param workorderId 生产工单主键
     * @param forceSchedule 排产检查FAIL时是否豁免开工（true=跳过排产强制开工，需配overrideReason）
     * @param overrideReason 豁免理由（forceSchedule=true且排产FAIL时必填，记入工单变更记录）
     * @return 每步检查结果列表 [{step, stepName, status:PASS/FAIL/SKIP/OVERRIDE, message, details}]
     */
    public List<java.util.Map<String, Object>> preStartCheck(Long workorderId, boolean forceSchedule, String overrideReason);

    /**
     * 创建生产工单（含BOM和工序参数）
     *
     * @param workorder 生产工单
     * @param bomList 工单BOM组成列表
     * @param paramList 工单工序参数值列表
     * @return 创建后的生产工单（含workorderId）
     */
    public ProWorkorder createWorkorderWithBom(ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList);

    /**
     * 查询生产工单详情（含BOM和工序参数）
     *
     * @param workorderId 生产工单主键
     * @return 生产工单详情VO
     */
    public ProWorkorderDetailVO getWorkorderDetail(Long workorderId);

    /**
     * 查询工单外协发料信息（App"外协按工单发料"入口）：返回该工单所有外协工序
     * (is_outsource=1)及其 BOM 发料行、默认厂商、是否已存在外协单（防重复建单）。
     *
     * @param workorderCode 工单编码
     * @return 外协发料信息 VO
     */
    public ProOutsourceWorkorderInfoVO getOutsourceInfoByCode(String workorderCode);

    /**
     * 查询工单工艺路线全部工序信息（新增加工单入口）：厂内/外协工序全部返回，
     * 含 BOM 发料行、扩展属性模板、已有加工单。
     *
     * @param workorderId 生产工单主键
     * @return 工序信息 VO（processes 字段）
     */
    public ProOutsourceWorkorderInfoVO getProcessInfoByWorkorderId(Long workorderId);

    /**
     * 修改生产工单（含BOM和工序参数）
     * 在一个事务中完成：工单头更新 → 旧BOM删除 + 新BOM插入 → 工序参数upsert
     *
     * @param workorder 生产工单
     * @param bomList 工单BOM组成列表（全量替换）
     * @param paramList 工单工序参数值列表（按templateId upsert）
     * @return 修改后的生产工单
     */
    public ProWorkorder updateWorkorderWithBom(ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList);

    /**
     * 偏离检测：比较提交的 BOM/参数 与 路线标准，返回偏离结果。
     * 纯计算，不持久化。前端据此弹窗询问用户是否创建变体。
     *
     * @param workorder 生产工单（含 productId、routeProductId）
     * @param bomList 提交的工单BOM列表
     * @param paramList 提交的工单工序参数列表
     * @return 偏离检测结果
     */
    public com.ruoyi.system.domain.mes.pro.ProWorkorderDeviationVO checkDeviation(
            ProWorkorder workorder, List<ProWorkorderBom> bomList, List<ProWorkorderParam> paramList);
}
