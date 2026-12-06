package com.ruoyi.system.domain.mes.pro;

import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 生产跟单规则对象 qxx_pro_follow_rule
 *
 * @author qixiaoxia
 */
public class ProFollowRule extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long ruleId;
    private Long factoryId;
    @Excel(name = "规则编码")
    private String ruleCode;
    @Excel(name = "规则名称")
    private String ruleName;
    /** GLOBAL / PROCESS */
    private String scopeType;
    private Long processId;
    private String processCode;
    private String processName;
    /** FIRST_PHOTO / PATROL / FINISH_CONFIRM / RECPT_CONFIRM / SALES_CONFIRM */
    @Excel(name = "任务类型", dictType = "mes_pro_follow_task_type")
    private String taskType;
    /** ON_START / INTERVAL / ON_EVENT */
    private String triggerType;
    private Integer intervalMinutes;
    private String needPhoto;
    private String needQty;
    private Integer dueMinutes;
    private String assigneeType;
    private String enableFlag;

    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getProcessId() { return processId; }
    public void setProcessId(Long processId) { this.processId = processId; }
    public String getProcessCode() { return processCode; }
    public void setProcessCode(String processCode) { this.processCode = processCode; }
    public String getProcessName() { return processName; }
    public void setProcessName(String processName) { this.processName = processName; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public Integer getIntervalMinutes() { return intervalMinutes; }
    public void setIntervalMinutes(Integer intervalMinutes) { this.intervalMinutes = intervalMinutes; }
    public String getNeedPhoto() { return needPhoto; }
    public void setNeedPhoto(String needPhoto) { this.needPhoto = needPhoto; }
    public String getNeedQty() { return needQty; }
    public void setNeedQty(String needQty) { this.needQty = needQty; }
    public Integer getDueMinutes() { return dueMinutes; }
    public void setDueMinutes(Integer dueMinutes) { this.dueMinutes = dueMinutes; }
    public String getAssigneeType() { return assigneeType; }
    public void setAssigneeType(String assigneeType) { this.assigneeType = assigneeType; }
    public String getEnableFlag() { return enableFlag; }
    public void setEnableFlag(String enableFlag) { this.enableFlag = enableFlag; }
}
