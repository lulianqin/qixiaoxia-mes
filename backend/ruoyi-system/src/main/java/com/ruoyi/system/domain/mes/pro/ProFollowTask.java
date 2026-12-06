package com.ruoyi.system.domain.mes.pro;

import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 生产跟单任务对象 qxx_pro_follow_task
 *
 * @author qixiaoxia
 */
public class ProFollowTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private Long followId;
    private Long factoryId;
    @Excel(name = "跟单编号")
    private String followCode;

    private Long workorderId;
    @Excel(name = "工单号")
    private String workorderCode;
    @Excel(name = "工单名称")
    private String workorderName;

    private Long taskId;
    private String taskCode;
    private Long processId;
    private String processCode;
    @Excel(name = "工序")
    private String processName;

    /** TASK / PRODUCT_RECPT / SALES_SHIPMENT / SALES_ORDER */
    private String targetType;
    private Long targetId;
    private String targetCode;
    private String targetName;

    private Long ruleId;
    @Excel(name = "任务类型", dictType = "mes_pro_follow_task_type")
    private String taskType;
    private String triggerType;
    private Integer periodNo;

    private Long assigneeUserId;
    @Excel(name = "负责人")
    private String assigneeName;

    @Excel(name = "任务标题")
    private String title;
    private String requirement;
    private String needPhoto;
    private String needQty;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "截止时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date dueTime;

    @Excel(name = "状态", dictType = "mes_pro_follow_status")
    private String status;
    private String onTimeFlag;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date doneTime;
    private String doneBy;
    private Long recordId;

    /** 跟进记录（详情返回，非持久化） */
    private List<ProFollowRecord> records;

    public Long getFollowId() { return followId; }
    public void setFollowId(Long followId) { this.followId = followId; }
    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }
    public String getFollowCode() { return followCode; }
    public void setFollowCode(String followCode) { this.followCode = followCode; }
    public Long getWorkorderId() { return workorderId; }
    public void setWorkorderId(Long workorderId) { this.workorderId = workorderId; }
    public String getWorkorderCode() { return workorderCode; }
    public void setWorkorderCode(String workorderCode) { this.workorderCode = workorderCode; }
    public String getWorkorderName() { return workorderName; }
    public void setWorkorderName(String workorderName) { this.workorderName = workorderName; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getTaskCode() { return taskCode; }
    public void setTaskCode(String taskCode) { this.taskCode = taskCode; }
    public Long getProcessId() { return processId; }
    public void setProcessId(Long processId) { this.processId = processId; }
    public String getProcessCode() { return processCode; }
    public void setProcessCode(String processCode) { this.processCode = processCode; }
    public String getProcessName() { return processName; }
    public void setProcessName(String processName) { this.processName = processName; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getTargetCode() { return targetCode; }
    public void setTargetCode(String targetCode) { this.targetCode = targetCode; }
    public String getTargetName() { return targetName; }
    public void setTargetName(String targetName) { this.targetName = targetName; }
    public Long getRuleId() { return ruleId; }
    public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public Integer getPeriodNo() { return periodNo; }
    public void setPeriodNo(Integer periodNo) { this.periodNo = periodNo; }
    public Long getAssigneeUserId() { return assigneeUserId; }
    public void setAssigneeUserId(Long assigneeUserId) { this.assigneeUserId = assigneeUserId; }
    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getRequirement() { return requirement; }
    public void setRequirement(String requirement) { this.requirement = requirement; }
    public String getNeedPhoto() { return needPhoto; }
    public void setNeedPhoto(String needPhoto) { this.needPhoto = needPhoto; }
    public String getNeedQty() { return needQty; }
    public void setNeedQty(String needQty) { this.needQty = needQty; }
    public Date getDueTime() { return dueTime; }
    public void setDueTime(Date dueTime) { this.dueTime = dueTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOnTimeFlag() { return onTimeFlag; }
    public void setOnTimeFlag(String onTimeFlag) { this.onTimeFlag = onTimeFlag; }
    public Date getDoneTime() { return doneTime; }
    public void setDoneTime(Date doneTime) { this.doneTime = doneTime; }
    public String getDoneBy() { return doneBy; }
    public void setDoneBy(String doneBy) { this.doneBy = doneBy; }
    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }
    public List<ProFollowRecord> getRecords() { return records; }
    public void setRecords(List<ProFollowRecord> records) { this.records = records; }
}
