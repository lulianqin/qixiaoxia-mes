package com.ruoyi.system.service.mes.pro.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.enums.TodoTypeEnum;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.pro.ProFollowConstants;
import com.ruoyi.system.domain.mes.pro.ProFollowRecord;
import com.ruoyi.system.domain.mes.pro.ProFollowRule;
import com.ruoyi.system.domain.mes.pro.ProFollowTask;
import com.ruoyi.system.domain.mes.pro.ProTask;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.sal.SalOrder;
import com.ruoyi.system.domain.mes.sys.SysTodoList;
import com.ruoyi.system.domain.mes.wm.WmProductRecpt;
import com.ruoyi.system.domain.mes.wm.WmProductSales;
import com.ruoyi.system.mapper.mes.pro.ProFollowRecordMapper;
import com.ruoyi.system.mapper.mes.pro.ProFollowRuleMapper;
import com.ruoyi.system.mapper.mes.pro.ProFollowTaskMapper;
import com.ruoyi.system.mapper.mes.pro.ProTaskMapper;
import com.ruoyi.system.mapper.mes.pro.ProWorkorderMapper;
import com.ruoyi.system.mapper.mes.sys.SysTodoListMapper;
import com.ruoyi.system.service.mes.pro.IProFollowService;
import com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator;

/**
 * 生产跟单服务实现
 *
 * @author qixiaoxia
 */
@Service
public class ProFollowServiceImpl implements IProFollowService
{
    private static final Logger log = LoggerFactory.getLogger(ProFollowServiceImpl.class);

    @Autowired private ProFollowTaskMapper taskMapper;
    @Autowired private ProFollowRecordMapper recordMapper;
    @Autowired private ProFollowRuleMapper ruleMapper;
    @Autowired private ProTaskMapper proTaskMapper;
    @Autowired private ProWorkorderMapper proWorkorderMapper;
    @Autowired private SysTodoListMapper todoMapper;
    @Autowired private AutoCodeGenerator autoCodeGenerator;

    // ==================== 查询 ====================

    @Override
    public List<ProFollowTask> selectProFollowTaskList(ProFollowTask query)
    {
        return taskMapper.selectProFollowTaskList(query);
    }

    @Override
    public List<ProFollowTask> selectMyTaskList(ProFollowTask query)
    {
        query.setAssigneeUserId(SecurityUtils.getUserId());
        return taskMapper.selectMyTaskList(query);
    }

    @Override
    public ProFollowTask selectDetail(Long followId)
    {
        ProFollowTask task = taskMapper.selectProFollowTaskByFollowId(followId);
        if (task == null)
        {
            throw new ServiceException("跟单任务不存在");
        }
        task.setRecords(recordMapper.selectByFollowId(followId));
        return task;
    }

    @Override
    public Map<String, Object> stats(ProFollowTask query)
    {
        List<Map<String, Object>> rows = taskMapper.selectFollowStats(query);
        int total = 0, onTime = 0, overdue = 0, pending = 0;
        for (Map<String, Object> row : rows)
        {
            total += number(row.get("totalCount"));
            onTime += number(row.get("onTimeCount"));
            overdue += number(row.get("overdueCount"));
            pending += number(row.get("pendingCount"));
        }
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalCount", total);
        summary.put("onTimeCount", onTime);
        summary.put("overdueCount", overdue);
        summary.put("pendingCount", pending);
        summary.put("onTimeRate", total == 0 ? 0 : Math.round(onTime * 1000.0 / total) / 10.0);
        Map<String, Object> result = new HashMap<>();
        result.put("rows", rows);
        result.put("summary", summary);
        return result;
    }

    // ==================== 写操作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertTask(ProFollowTask task)
    {
        if (StringUtils.isEmpty(task.getTaskType()))
        {
            throw new ServiceException("请选择跟单任务类型");
        }
        if (!isValidType(task.getTaskType()))
        {
            throw new ServiceException("不支持的跟单任务类型");
        }
        if (task.getTaskId() != null)
        {
            fillFromTask(task);
        }
        if (StringUtils.isEmpty(task.getTitle()))
        {
            task.setTitle(buildTitle(task.getProcessName(), typeLabel(task.getTaskType())));
        }
        if (StringUtils.isEmpty(task.getTargetType()))
        {
            task.setTargetType(ProFollowConstants.TARGET_TASK);
        }
        if (task.getDueTime() == null)
        {
            task.setDueTime(plusMinutes(new Date(), 60));
        }
        task.setPeriodNo(task.getPeriodNo() == null ? 0 : task.getPeriodNo());
        task.setStatus(ProFollowConstants.STATUS_PENDING);
        task.setCreateBy(currentUsername());
        task.setCreateTime(new Date());
        insertAndTodo(task);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateTask(ProFollowTask task)
    {
        if (task.getFollowId() == null)
        {
            throw new ServiceException("缺少跟单任务标识");
        }
        ProFollowTask exist = taskMapper.selectProFollowTaskByFollowId(task.getFollowId());
        if (exist == null)
        {
            throw new ServiceException("跟单任务不存在");
        }
        task.setUpdateBy(currentUsername());
        task.setUpdateTime(new Date());
        return taskMapper.updateProFollowTask(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteByIds(Long[] followIds)
    {
        if (followIds == null || followIds.length == 0)
        {
            return 0;
        }
        recordMapper.deleteByFollowIds(followIds);
        return taskMapper.deleteProFollowTaskByFollowIds(followIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(ProFollowRecord input)
    {
        if (input.getFollowId() == null)
        {
            throw new ServiceException("缺少跟单任务标识");
        }
        ProFollowTask task = taskMapper.selectProFollowTaskByFollowId(input.getFollowId());
        if (task == null)
        {
            throw new ServiceException("跟单任务不存在");
        }
        if (ProFollowConstants.STATUS_DONE.equals(task.getStatus())
                || ProFollowConstants.STATUS_CANCELED.equals(task.getStatus())
                || ProFollowConstants.STATUS_SKIPPED.equals(task.getStatus()))
        {
            throw new ServiceException("当前跟单任务已结束，不能重复提交");
        }
        validateSubmit(task, input);
        Date now = new Date();
        ProFollowRecord record = buildRecord(task, input, now);
        recordMapper.insertProFollowRecord(record);
        finishTask(task, record.getRecordId(), now);
        completeTodos(task.getFollowId());
        if (ProFollowConstants.TYPE_PATROL.equals(task.getTaskType()))
        {
            createNextPatrol(task);
        }
        return record.getRecordId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int startTask(Long followId)
    {
        ProFollowTask task = taskMapper.selectProFollowTaskByFollowId(followId);
        if (task == null)
        {
            throw new ServiceException("跟单任务不存在");
        }
        if (!ProFollowConstants.STATUS_PENDING.equals(task.getStatus())
                && !ProFollowConstants.STATUS_OVERDUE.equals(task.getStatus()))
        {
            throw new ServiceException("当前状态不能开始执行");
        }
        ProFollowTask update = new ProFollowTask();
        update.setFollowId(followId);
        update.setStatus(ProFollowConstants.STATUS_DOING);
        update.setUpdateBy(currentUsername());
        update.setUpdateTime(new Date());
        return taskMapper.updateProFollowTask(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int skipTask(Long followId, String reason)
    {
        ProFollowTask task = taskMapper.selectProFollowTaskByFollowId(followId);
        if (task == null)
        {
            throw new ServiceException("跟单任务不存在");
        }
        if (ProFollowConstants.STATUS_DONE.equals(task.getStatus()))
        {
            throw new ServiceException("已完成任务不能跳过");
        }
        ProFollowTask update = new ProFollowTask();
        update.setFollowId(followId);
        update.setStatus(ProFollowConstants.STATUS_SKIPPED);
        update.setRemark(StringUtils.isEmpty(reason) ? "手工跳过" : reason);
        update.setUpdateBy(currentUsername());
        update.setUpdateTime(new Date());
        int rows = taskMapper.updateProFollowTask(update);
        completeTodos(followId);
        return rows;
    }

    @Override
    public Map<String, Object> mySummary()
    {
        List<Map<String, Object>> rows = taskMapper.selectMyStatusCounts(SecurityUtils.getUserId());
        int pending = 0, doing = 0, overdue = 0, done = 0, total = 0;
        if (rows != null)
        {
            for (Map<String, Object> row : rows)
            {
                String status = row.get("status") == null ? null : String.valueOf(row.get("status"));
                int cnt = number(row.get("cnt"));
                total += cnt;
                if (ProFollowConstants.STATUS_PENDING.equals(status)) pending = cnt;
                else if (ProFollowConstants.STATUS_DOING.equals(status)) doing = cnt;
                else if (ProFollowConstants.STATUS_OVERDUE.equals(status)) overdue = cnt;
                else if (ProFollowConstants.STATUS_DONE.equals(status)) done = cnt;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("pendingCount", pending + doing);
        result.put("overdueCount", overdue);
        result.put("doneCount", done);
        result.put("totalCount", total);
        return result;
    }

    // ==================== 跟单规则配置 ====================

    @Override
    public List<ProFollowRule> selectRuleList(ProFollowRule query)
    {
        return ruleMapper.selectProFollowRuleList(query);
    }

    @Override
    public ProFollowRule selectRuleDetail(Long ruleId)
    {
        ProFollowRule rule = ruleMapper.selectProFollowRuleByRuleId(ruleId);
        if (rule == null)
        {
            throw new ServiceException("跟单规则不存在");
        }
        return rule;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertRule(ProFollowRule rule)
    {
        validateRule(rule);
        rule.setRuleId(null);
        rule.setCreateBy(currentUsername());
        rule.setCreateTime(new Date());
        applyRuleDefaults(rule);
        return ruleMapper.insertProFollowRule(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateRule(ProFollowRule rule)
    {
        if (rule.getRuleId() == null)
        {
            throw new ServiceException("缺少规则标识");
        }
        selectRuleDetail(rule.getRuleId());
        validateRule(rule);
        applyRuleDefaults(rule);
        rule.setUpdateBy(currentUsername());
        rule.setUpdateTime(new Date());
        return ruleMapper.updateProFollowRule(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteRules(Long[] ruleIds)
    {
        if (ruleIds == null || ruleIds.length == 0)
        {
            return 0;
        }
        return ruleMapper.deleteProFollowRuleByRuleIds(ruleIds);
    }

    private void validateRule(ProFollowRule rule)
    {
        if (StringUtils.isEmpty(rule.getRuleCode()) || StringUtils.isEmpty(rule.getRuleName()))
        {
            throw new ServiceException("请填写规则编码和规则名称");
        }
        if (!isValidType(rule.getTaskType()))
        {
            throw new ServiceException("请选择有效的任务类型");
        }
        if (StringUtils.isEmpty(rule.getTriggerType()))
        {
            throw new ServiceException("请选择触发方式");
        }
        if ("PROCESS".equals(rule.getScopeType()) && rule.getProcessId() == null)
        {
            throw new ServiceException("指定工序范围时必须选择工序");
        }
        if (ProFollowConstants.TRIGGER_INTERVAL.equals(rule.getTriggerType())
                && (rule.getIntervalMinutes() == null || rule.getIntervalMinutes() <= 0))
        {
            throw new ServiceException("周期触发必须填写大于 0 的巡检间隔");
        }
    }

    private void applyRuleDefaults(ProFollowRule rule)
    {
        if (StringUtils.isEmpty(rule.getScopeType())) rule.setScopeType("GLOBAL");
        if (rule.getDueMinutes() == null) rule.setDueMinutes(60);
        if (StringUtils.isEmpty(rule.getNeedPhoto())) rule.setNeedPhoto(ProFollowConstants.NO);
        if (StringUtils.isEmpty(rule.getNeedQty())) rule.setNeedQty(ProFollowConstants.NO);
        if (StringUtils.isEmpty(rule.getAssigneeType())) rule.setAssigneeType(ProFollowConstants.ASSIGNEE_PROCESS_OWNER);
        if (StringUtils.isEmpty(rule.getEnableFlag())) rule.setEnableFlag("1");
        if (!ProFollowConstants.TRIGGER_INTERVAL.equals(rule.getTriggerType()))
        {
            rule.setIntervalMinutes(null);
        }
        if (!"PROCESS".equals(rule.getScopeType()))
        {
            rule.setProcessId(null);
            rule.setProcessCode(null);
            rule.setProcessName(null);
        }
    }

    @Override
    public int scanOverdue()
    {
        List<ProFollowTask> overdue = taskMapper.selectOverdueForReminder();
        if (overdue == null || overdue.isEmpty())
        {
            return 0;
        }
        List<Long> ids = new ArrayList<>();
        for (ProFollowTask task : overdue)
        {
            ids.add(task.getFollowId());
            try
            {
                taskMapper.insertOverdueReminderTodo(task.getFactoryId(), task.getAssigneeUserId(),
                        "跟单任务已逾期：" + task.getTitle(), task.getFollowId(),
                        task.getFollowCode(), task.getDueTime());
            }
            catch (Exception e)
            {
                log.error("生成跟单逾期催办待办失败, followId={}", task.getFollowId(), e);
            }
        }
        return taskMapper.markOverdueByIds(ids);
    }

    // ==================== 业务事件钩子 ====================

    @Override
    public void onTaskStarted(Long taskId)
    {
        try
        {
            ProTask task = proTaskMapper.selectProTaskByTaskId(taskId);
            if (task == null)
            {
                return;
            }
            ProWorkorder workorder = loadWorkorder(task.getWorkorderId());
            List<ProFollowRule> rules = loadRules();
            ProFollowRule first = findRule(rules, ProFollowConstants.TYPE_FIRST_PHOTO,
                    ProFollowConstants.TRIGGER_ON_START, task.getProcessId());
            if (first != null && taskMapper.selectActiveByTaskAndType(taskId, first.getTaskType()) == null)
            {
                createForTask(first, task, workorder, 0, plusMinutes(new Date(), first.getDueMinutes()));
            }
            ProFollowRule patrol = findRule(rules, ProFollowConstants.TYPE_PATROL,
                    ProFollowConstants.TRIGGER_INTERVAL, task.getProcessId());
            if (patrol != null && taskMapper.selectActiveByTaskAndType(taskId, patrol.getTaskType()) == null)
            {
                int interval = patrol.getIntervalMinutes() == null ? 120 : patrol.getIntervalMinutes();
                createForTask(patrol, task, workorder, 1, plusMinutes(new Date(), interval));
            }
        }
        catch (Exception e)
        {
            log.error("生成工序跟单任务失败, taskId={}", taskId, e);
        }
    }

    @Override
    public void onTaskCompleted(Long taskId)
    {
        try
        {
            ProTask task = proTaskMapper.selectProTaskByTaskId(taskId);
            if (task == null)
            {
                return;
            }
            ProWorkorder workorder = loadWorkorder(task.getWorkorderId());
            closePatrolTasks(taskId);
            ProFollowRule finish = findRule(loadRules(), ProFollowConstants.TYPE_FINISH_CONFIRM,
                    ProFollowConstants.TRIGGER_ON_EVENT, task.getProcessId());
            if (finish != null && taskMapper.selectActiveByTaskAndType(taskId, finish.getTaskType()) == null)
            {
                createForTask(finish, task, workorder, 0, plusMinutes(new Date(), finish.getDueMinutes()));
            }
        }
        catch (Exception e)
        {
            log.error("生成完工确认跟单任务失败, taskId={}", taskId, e);
        }
    }

    @Override
    public void onWorkorderClosed(Long workorderId)
    {
        try
        {
            List<ProFollowTask> active = taskMapper.selectActiveByWorkorderId(workorderId);
            for (ProFollowTask task : active)
            {
                cancelTask(task, "工单已结束，自动关闭");
            }
        }
        catch (Exception e)
        {
            log.error("关闭工单跟单任务失败, workorderId={}", workorderId, e);
        }
    }

    @Override
    public void onProductRecptCreated(WmProductRecpt recpt)
    {
        try
        {
            if (recpt == null || recpt.getRecptId() == null
                    || !taskMapper.selectActiveByTarget(ProFollowConstants.TARGET_PRODUCT_RECPT, recpt.getRecptId()).isEmpty())
            {
                return;
            }
            ProFollowRule rule = findRule(loadRules(), ProFollowConstants.TYPE_RECPT_CONFIRM,
                    ProFollowConstants.TRIGGER_ON_EVENT, null);
            if (rule == null)
            {
                return;
            }
            ProWorkorder workorder = loadWorkorder(recpt.getWorkorderId());
            ProFollowTask task = newTargetTask(rule, ProFollowConstants.TARGET_PRODUCT_RECPT, recpt.getRecptId(),
                    recpt.getRecptCode(), firstNonBlank(recpt.getRecptName(), recpt.getRecptCode()), recpt.getWorkorderId(),
                    recpt.getWorkorderCode(), workorder == null ? null : workorder.getWorkorderName());
            fillAssignee(task, rule.getAssigneeType(), null, workorder);
            insertAndTodo(task);
        }
        catch (Exception e)
        {
            log.error("生成入库跟单任务失败, recptId={}", recpt == null ? null : recpt.getRecptId(), e);
        }
    }

    @Override
    public void onProductSalesCreated(WmProductSales sales)
    {
        try
        {
            if (sales == null || sales.getSalesId() == null
                    || !taskMapper.selectActiveByTarget(ProFollowConstants.TARGET_SALES_SHIPMENT, sales.getSalesId()).isEmpty())
            {
                return;
            }
            ProFollowRule rule = findRule(loadRules(), ProFollowConstants.TYPE_SALES_CONFIRM,
                    ProFollowConstants.TRIGGER_ON_EVENT, null);
            if (rule == null)
            {
                return;
            }
            ProFollowTask task = newTargetTask(rule, ProFollowConstants.TARGET_SALES_SHIPMENT, sales.getSalesId(),
                    sales.getSalesCode(), firstNonBlank(sales.getSalesName(), sales.getSalesCode()), null, null, null);
            fillAssignee(task, ProFollowConstants.ASSIGNEE_CREATOR, null, null);
            insertAndTodo(task);
        }
        catch (Exception e)
        {
            log.error("生成销售出库跟单任务失败, salesId={}", sales == null ? null : sales.getSalesId(), e);
        }
    }

    @Override
    public void onSalesOrderAccepted(SalOrder order)
    {
        try
        {
            if (order == null || order.getOrderId() == null
                    || !taskMapper.selectActiveByTarget(ProFollowConstants.TARGET_SALES_ORDER, order.getOrderId()).isEmpty())
            {
                return;
            }
            ProFollowRule rule = findRule(loadRules(), ProFollowConstants.TYPE_SALES_CONFIRM,
                    ProFollowConstants.TRIGGER_ON_EVENT, null);
            if (rule == null)
            {
                return;
            }
            ProFollowTask task = newTargetTask(rule, ProFollowConstants.TARGET_SALES_ORDER, order.getOrderId(),
                    order.getOrderCode(), firstNonBlank(order.getOrderName(), order.getOrderCode()), null, null, null);
            fillAssignee(task, ProFollowConstants.ASSIGNEE_CREATOR, null, null);
            insertAndTodo(task);
        }
        catch (Exception e)
        {
            log.error("生成销售订单跟单任务失败, orderId={}", order == null ? null : order.getOrderId(), e);
        }
    }

    // ==================== 内部：任务构建 ====================

    private ProFollowTask createForTask(ProFollowRule rule, ProTask task, ProWorkorder workorder, int periodNo, Date due)
    {
        ProFollowTask t = new ProFollowTask();
        t.setRuleId(rule.getRuleId());
        t.setTaskType(rule.getTaskType());
        t.setTriggerType(rule.getTriggerType());
        t.setPeriodNo(periodNo);
        t.setNeedPhoto(rule.getNeedPhoto());
        t.setNeedQty(rule.getNeedQty());
        t.setDueTime(due);
        t.setWorkorderId(task.getWorkorderId());
        t.setWorkorderCode(task.getWorkorderCode());
        t.setWorkorderName(firstNonBlank(task.getWorkorderName(), workorder == null ? null : workorder.getWorkorderName()));
        t.setTaskId(task.getTaskId());
        t.setTaskCode(task.getTaskCode());
        t.setProcessId(task.getProcessId());
        t.setProcessCode(task.getProcessCode());
        t.setProcessName(task.getProcessName());
        t.setTargetType(ProFollowConstants.TARGET_TASK);
        t.setTargetId(task.getTaskId());
        t.setTargetCode(task.getTaskCode());
        t.setTargetName(firstNonBlank(task.getTaskName(), task.getProcessName()));
        t.setTitle(buildTitle(task.getProcessName(), rule.getRuleName()));
        t.setRequirement(buildRequirement(rule));
        fillAssignee(t, rule.getAssigneeType(), task, workorder);
        insertAndTodo(t);
        return t;
    }

    private ProFollowTask newTargetTask(ProFollowRule rule, String targetType, Long targetId, String targetCode,
                                        String targetName, Long workorderId, String workorderCode, String workorderName)
    {
        ProFollowTask t = new ProFollowTask();
        t.setRuleId(rule.getRuleId());
        t.setTaskType(rule.getTaskType());
        t.setTriggerType(rule.getTriggerType());
        t.setPeriodNo(0);
        t.setNeedPhoto(rule.getNeedPhoto());
        t.setNeedQty(rule.getNeedQty());
        t.setDueTime(plusMinutes(new Date(), rule.getDueMinutes()));
        t.setTargetType(targetType);
        t.setTargetId(targetId);
        t.setTargetCode(targetCode);
        t.setTargetName(targetName);
        t.setWorkorderId(workorderId);
        t.setWorkorderCode(workorderCode);
        t.setWorkorderName(workorderName);
        t.setTitle(buildTitle(targetName, rule.getRuleName()));
        t.setRequirement(buildRequirement(rule));
        return t;
    }

    private void insertAndTodo(ProFollowTask task)
    {
        task.setFollowCode(generateCode());
        task.setStatus(ProFollowConstants.STATUS_PENDING);
        if (task.getCreateBy() == null)
        {
            task.setCreateBy(currentUsername());
        }
        if (task.getCreateTime() == null)
        {
            task.setCreateTime(new Date());
        }
        taskMapper.insertProFollowTask(task);
        createTodo(task);
    }

    private void createTodo(ProFollowTask task)
    {
        SysTodoList todo = new SysTodoList();
        todo.setUserId(task.getAssigneeUserId());
        todo.setTodoTitle("跟单任务：" + task.getTitle());
        todo.setTodoType(TodoTypeEnum.PRO_FOLLOW.getCode());
        todo.setSourceDocId(task.getFollowId());
        todo.setSourceDocType(ProFollowConstants.TODO_SOURCE_TYPE);
        todo.setSourceDocCode(task.getFollowCode());
        todo.setPriority("NORMAL");
        todo.setStatus("PENDING");
        todo.setDeadline(task.getDueTime());
        todo.setCreateBy(currentUsername());
        todo.setCreateTime(new Date());
        todoMapper.insertSysTodoList(todo);
    }

    private void finishTask(ProFollowTask task, Long recordId, Date now)
    {
        ProFollowTask update = new ProFollowTask();
        update.setFollowId(task.getFollowId());
        update.setStatus(ProFollowConstants.STATUS_DONE);
        update.setDoneTime(now);
        update.setOnTimeFlag(task.getDueTime() == null || !now.after(task.getDueTime())
                ? ProFollowConstants.YES : ProFollowConstants.NO);
        update.setDoneBy(currentUsername());
        update.setRecordId(recordId);
        update.setUpdateBy(currentUsername());
        update.setUpdateTime(now);
        taskMapper.updateProFollowTask(update);
    }

    private void createNextPatrol(ProFollowTask done)
    {
        ProFollowRule rule = done.getRuleId() == null ? null : ruleMapper.selectProFollowRuleByRuleId(done.getRuleId());
        int interval = rule != null && rule.getIntervalMinutes() != null ? rule.getIntervalMinutes() : 120;
        ProFollowTask next = new ProFollowTask();
        next.setRuleId(done.getRuleId());
        next.setTaskType(ProFollowConstants.TYPE_PATROL);
        next.setTriggerType(ProFollowConstants.TRIGGER_INTERVAL);
        next.setPeriodNo((done.getPeriodNo() == null ? 0 : done.getPeriodNo()) + 1);
        next.setNeedPhoto(done.getNeedPhoto());
        next.setNeedQty(done.getNeedQty());
        next.setDueTime(plusMinutes(new Date(), interval));
        next.setWorkorderId(done.getWorkorderId());
        next.setWorkorderCode(done.getWorkorderCode());
        next.setWorkorderName(done.getWorkorderName());
        next.setTaskId(done.getTaskId());
        next.setTaskCode(done.getTaskCode());
        next.setProcessId(done.getProcessId());
        next.setProcessCode(done.getProcessCode());
        next.setProcessName(done.getProcessName());
        next.setTargetType(done.getTargetType());
        next.setTargetId(done.getTargetId());
        next.setTargetCode(done.getTargetCode());
        next.setTargetName(done.getTargetName());
        next.setAssigneeUserId(done.getAssigneeUserId());
        next.setAssigneeName(done.getAssigneeName());
        next.setTitle(done.getTitle());
        next.setRequirement(done.getRequirement());
        insertAndTodo(next);
    }

    private void closePatrolTasks(Long taskId)
    {
        for (ProFollowTask active : taskMapper.selectActiveByTaskId(taskId))
        {
            if (ProFollowConstants.TYPE_PATROL.equals(active.getTaskType()))
            {
                cancelTask(active, "工序已完工，自动关闭");
            }
        }
    }

    private void cancelTask(ProFollowTask task, String reason)
    {
        ProFollowTask update = new ProFollowTask();
        update.setFollowId(task.getFollowId());
        update.setStatus(ProFollowConstants.STATUS_CANCELED);
        update.setRemark(reason);
        update.setUpdateBy(currentUsername());
        update.setUpdateTime(new Date());
        taskMapper.updateProFollowTask(update);
        completeTodos(task.getFollowId());
    }

    private void completeTodos(Long followId)
    {
        List<SysTodoList> todos = todoMapper.selectPendingBySource(ProFollowConstants.TODO_SOURCE_TYPE, followId);
        if (todos == null)
        {
            return;
        }
        Date now = new Date();
        for (SysTodoList todo : todos)
        {
            SysTodoList update = new SysTodoList();
            update.setTodoId(todo.getTodoId());
            update.setStatus("COMPLETED");
            update.setHandleTime(now);
            update.setHandleResult("已处理");
            todoMapper.updateSysTodoList(update);
        }
    }

    // ==================== 内部：规则与人员 ====================

    private List<ProFollowRule> loadRules()
    {
        List<ProFollowRule> rules = ruleMapper.selectEnabledRules();
        if (rules != null && !rules.isEmpty())
        {
            return rules;
        }
        return defaultRules();
    }

    private List<ProFollowRule> defaultRules()
    {
        List<ProFollowRule> rules = new ArrayList<>();
        rules.add(defaultRule(ProFollowConstants.TYPE_FIRST_PHOTO, ProFollowConstants.TRIGGER_ON_START, 60, "Y", "N"));
        ProFollowRule patrol = defaultRule(ProFollowConstants.TYPE_PATROL, ProFollowConstants.TRIGGER_INTERVAL, 60, "Y", "Y");
        patrol.setIntervalMinutes(120);
        rules.add(patrol);
        rules.add(defaultRule(ProFollowConstants.TYPE_FINISH_CONFIRM, ProFollowConstants.TRIGGER_ON_EVENT, 30, "N", "Y"));
        ProFollowRule recpt = defaultRule(ProFollowConstants.TYPE_RECPT_CONFIRM, ProFollowConstants.TRIGGER_ON_EVENT, 120, "N", "Y");
        recpt.setAssigneeType(ProFollowConstants.ASSIGNEE_WORKORDER_OWNER);
        rules.add(recpt);
        ProFollowRule sales = defaultRule(ProFollowConstants.TYPE_SALES_CONFIRM, ProFollowConstants.TRIGGER_ON_EVENT, 120, "N", "N");
        sales.setAssigneeType(ProFollowConstants.ASSIGNEE_CREATOR);
        rules.add(sales);
        return rules;
    }

    private ProFollowRule defaultRule(String type, String trigger, int dueMinutes, String needPhoto, String needQty)
    {
        ProFollowRule rule = new ProFollowRule();
        rule.setRuleCode("DEFAULT_" + type);
        rule.setRuleName(typeLabel(type));
        rule.setScopeType("GLOBAL");
        rule.setTaskType(type);
        rule.setTriggerType(trigger);
        rule.setDueMinutes(dueMinutes);
        rule.setNeedPhoto(needPhoto);
        rule.setNeedQty(needQty);
        rule.setAssigneeType(ProFollowConstants.ASSIGNEE_PROCESS_OWNER);
        return rule;
    }

    private ProFollowRule findRule(List<ProFollowRule> rules, String type, String trigger, Long processId)
    {
        ProFollowRule global = null;
        for (ProFollowRule rule : rules)
        {
            if (!type.equals(rule.getTaskType()) || !trigger.equals(rule.getTriggerType()))
            {
                continue;
            }
            if ("PROCESS".equals(rule.getScopeType()))
            {
                if (processId != null && processId.equals(rule.getProcessId()))
                {
                    return rule;
                }
                continue;
            }
            if (global == null)
            {
                global = rule;
            }
        }
        return global;
    }

    private void fillAssignee(ProFollowTask task, String assigneeType, ProTask proTask, ProWorkorder workorder)
    {
        String type = StringUtils.isEmpty(assigneeType) ? ProFollowConstants.ASSIGNEE_PROCESS_OWNER : assigneeType;
        if (ProFollowConstants.ASSIGNEE_WORKORDER_OWNER.equals(type) && workorder != null)
        {
            task.setAssigneeUserId(workorder.getOwnerId());
            task.setAssigneeName(workorder.getOwnerName());
        }
        else if (ProFollowConstants.ASSIGNEE_CREATOR.equals(type))
        {
            task.setAssigneeUserId(currentUserId());
            task.setAssigneeName(currentNickName());
        }
        else if (proTask != null)
        {
            task.setAssigneeUserId(proTask.getLeaderId());
            task.setAssigneeName(firstNonBlank(proTask.getLeaderNick(), proTask.getLeaderName()));
        }
        if (task.getAssigneeUserId() == null && task.getAssigneeName() == null && workorder != null)
        {
            task.setAssigneeUserId(workorder.getOwnerId());
            task.setAssigneeName(workorder.getOwnerName());
        }
    }

    private ProWorkorder loadWorkorder(Long workorderId)
    {
        return workorderId == null ? null : proWorkorderMapper.selectProWorkorderByWorkorderId(workorderId);
    }

    // ==================== 内部：校验与快照 ====================

    private void fillFromTask(ProFollowTask task)
    {
        ProTask proTask = proTaskMapper.selectProTaskByTaskId(task.getTaskId());
        if (proTask == null)
        {
            throw new ServiceException("关联工序任务不存在");
        }
        task.setWorkorderId(proTask.getWorkorderId());
        task.setWorkorderCode(proTask.getWorkorderCode());
        task.setWorkorderName(proTask.getWorkorderName());
        task.setTaskCode(proTask.getTaskCode());
        task.setProcessId(proTask.getProcessId());
        task.setProcessCode(proTask.getProcessCode());
        task.setProcessName(proTask.getProcessName());
        task.setTargetType(ProFollowConstants.TARGET_TASK);
        task.setTargetId(proTask.getTaskId());
        task.setTargetCode(proTask.getTaskCode());
        task.setTargetName(firstNonBlank(proTask.getTaskName(), proTask.getProcessName()));
        if (task.getAssigneeUserId() == null && task.getAssigneeName() == null)
        {
            task.setAssigneeUserId(proTask.getLeaderId());
            task.setAssigneeName(firstNonBlank(proTask.getLeaderNick(), proTask.getLeaderName()));
        }
    }

    private void validateSubmit(ProFollowTask task, ProFollowRecord input)
    {
        if (ProFollowConstants.YES.equals(task.getNeedPhoto()) && StringUtils.isEmpty(input.getImages()))
        {
            throw new ServiceException("请上传现场照片后再提交");
        }
        if (ProFollowConstants.YES.equals(task.getNeedQty()) && input.getProgressQty() == null)
        {
            throw new ServiceException("请填写进度数量");
        }
        if (input.getImages() != null && input.getImages().length() > ProFollowConstants.MAX_IMAGES_LEN)
        {
            throw new ServiceException("现场照片过多，请减少后重试");
        }
    }

    private ProFollowRecord buildRecord(ProFollowTask task, ProFollowRecord input, Date now)
    {
        ProFollowRecord record = new ProFollowRecord();
        record.setFollowId(task.getFollowId());
        record.setFollowCode(task.getFollowCode());
        record.setWorkorderId(task.getWorkorderId());
        record.setWorkorderCode(task.getWorkorderCode());
        record.setWorkorderName(task.getWorkorderName());
        record.setTaskId(task.getTaskId());
        record.setTaskCode(task.getTaskCode());
        record.setProcessId(task.getProcessId());
        record.setProcessName(task.getProcessName());
        record.setTargetType(task.getTargetType());
        record.setTargetId(task.getTargetId());
        record.setTargetCode(task.getTargetCode());
        record.setProgressQty(input.getProgressQty());
        record.setDescription(StringUtils.trim(input.getDescription()));
        record.setImages(input.getImages());
        record.setExceptionId(input.getExceptionId());
        record.setExceptionCode(input.getExceptionCode());
        record.setReporterId(currentUserId());
        record.setReporterName(currentNickName());
        record.setReportTime(now);
        record.setCreateBy(currentUsername());
        record.setCreateTime(now);
        return record;
    }

    // ==================== 工具 ====================

    private boolean isValidType(String type)
    {
        return ProFollowConstants.TYPE_FIRST_PHOTO.equals(type)
                || ProFollowConstants.TYPE_PATROL.equals(type)
                || ProFollowConstants.TYPE_FINISH_CONFIRM.equals(type)
                || ProFollowConstants.TYPE_RECPT_CONFIRM.equals(type)
                || ProFollowConstants.TYPE_SALES_CONFIRM.equals(type);
    }

    private String typeLabel(String type)
    {
        if (ProFollowConstants.TYPE_FIRST_PHOTO.equals(type)) return "首件拍照登记";
        if (ProFollowConstants.TYPE_PATROL.equals(type)) return "周期巡检";
        if (ProFollowConstants.TYPE_FINISH_CONFIRM.equals(type)) return "完工确认";
        if (ProFollowConstants.TYPE_RECPT_CONFIRM.equals(type)) return "入库确认";
        if (ProFollowConstants.TYPE_SALES_CONFIRM.equals(type)) return "出库/销售跟进";
        return "跟单任务";
    }

    private String buildTitle(String prefix, String name)
    {
        String title = StringUtils.isEmpty(prefix) ? name : prefix + "-" + name;
        return title == null ? "跟单任务" : (title.length() > 255 ? title.substring(0, 255) : title);
    }

    private String buildRequirement(ProFollowRule rule)
    {
        StringBuilder sb = new StringBuilder(rule.getRuleName() == null ? "请按要求执行" : rule.getRuleName());
        if (ProFollowConstants.YES.equals(rule.getNeedPhoto()))
        {
            sb.append("，需上传现场照片");
        }
        if (ProFollowConstants.YES.equals(rule.getNeedQty()))
        {
            sb.append("，需填写进度数量");
        }
        return sb.toString();
    }

    private String generateCode()
    {
        try
        {
            return autoCodeGenerator.genSerialCode(ProFollowConstants.RULE_CODE, null);
        }
        catch (Exception e)
        {
            log.warn("跟单编码规则不可用，使用降级编码", e);
        }
        return "FL" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6);
    }

    private Date plusMinutes(Date base, Integer minutes)
    {
        int m = minutes == null ? 60 : minutes;
        return new Date(base.getTime() + m * 60_000L);
    }

    private String currentUsername()
    {
        try { return SecurityUtils.getUsername(); } catch (Exception e) { return "system"; }
    }

    private Long currentUserId()
    {
        try { return SecurityUtils.getUserId(); } catch (Exception e) { return null; }
    }

    private String currentNickName()
    {
        try
        {
            return SecurityUtils.getLoginUser().getUser().getNickName();
        }
        catch (Exception e)
        {
            return currentUsername();
        }
    }

    private String firstNonBlank(String a, String b)
    {
        return StringUtils.isEmpty(a) ? b : a;
    }

    private int number(Object value)
    {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }
}
