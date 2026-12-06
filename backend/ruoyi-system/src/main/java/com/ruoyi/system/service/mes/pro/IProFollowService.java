package com.ruoyi.system.service.mes.pro;

import java.util.List;
import java.util.Map;
import com.ruoyi.system.domain.mes.pro.ProFollowRecord;
import com.ruoyi.system.domain.mes.pro.ProFollowRule;
import com.ruoyi.system.domain.mes.pro.ProFollowTask;
import com.ruoyi.system.domain.mes.sal.SalOrder;
import com.ruoyi.system.domain.mes.wm.WmProductRecpt;
import com.ruoyi.system.domain.mes.wm.WmProductSales;

/**
 * 生产跟单服务
 *
 * @author qixiaoxia
 */
public interface IProFollowService
{
    List<ProFollowTask> selectProFollowTaskList(ProFollowTask query);

    List<ProFollowTask> selectMyTaskList(ProFollowTask query);

    ProFollowTask selectDetail(Long followId);

    int insertTask(ProFollowTask task);

    int updateTask(ProFollowTask task);

    int deleteByIds(Long[] followIds);

    /** 移动端提交跟进记录并完成任务 */
    Long submit(ProFollowRecord record);

    /** 认领/开始执行 */
    int startTask(Long followId);

    /** 跳过任务 */
    int skipTask(Long followId, String reason);

    Map<String, Object> stats(ProFollowTask query);

    /** 移动端我的任务状态计数（动态 tab） */
    Map<String, Object> mySummary();

    // ---- 跟单规则配置 ----

    List<ProFollowRule> selectRuleList(ProFollowRule query);

    ProFollowRule selectRuleDetail(Long ruleId);

    int insertRule(ProFollowRule rule);

    int updateRule(ProFollowRule rule);

    int deleteRules(Long[] ruleIds);

    /** 逾期扫描（定时任务调用） */
    int scanOverdue();

    // ---- 业务事件钩子（供其他 Service 调用，失败不影响主流程） ----

    void onTaskStarted(Long taskId);

    void onTaskCompleted(Long taskId);

    void onWorkorderClosed(Long workorderId);

    void onProductRecptCreated(WmProductRecpt recpt);

    void onProductSalesCreated(WmProductSales sales);

    void onSalesOrderAccepted(SalOrder order);
}
