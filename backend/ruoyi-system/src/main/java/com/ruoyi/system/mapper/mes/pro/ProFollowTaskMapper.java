package com.ruoyi.system.mapper.mes.pro;

import java.util.Date;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.common.annotation.SkipFactoryId;
import com.ruoyi.system.domain.mes.pro.ProFollowTask;

/**
 * 生产跟单任务 Mapper
 *
 * @author qixiaoxia
 */
public interface ProFollowTaskMapper
{
    List<ProFollowTask> selectProFollowTaskList(ProFollowTask query);

    List<ProFollowTask> selectMyTaskList(ProFollowTask query);

    ProFollowTask selectProFollowTaskByFollowId(Long followId);

    int insertProFollowTask(ProFollowTask task);

    int updateProFollowTask(ProFollowTask task);

    int deleteProFollowTaskByFollowIds(Long[] followIds);

    /** 同一工序任务+类型的未完成任务（幂等用） */
    ProFollowTask selectActiveByTaskAndType(@Param("taskId") Long taskId, @Param("taskType") String taskType);

    /** 同一工序任务的全部未完成任务（完工/取消时批量关闭） */
    List<ProFollowTask> selectActiveByTaskId(Long taskId);

    /** 同一跟进对象的未完成任务 */
    List<ProFollowTask> selectActiveByTarget(@Param("targetType") String targetType, @Param("targetId") Long targetId);

    /** 同一工单的未完成任务（工单完工/取消时批量关闭） */
    List<ProFollowTask> selectActiveByWorkorderId(Long workorderId);

    /** 逾期扫描（无登录上下文，跨工厂）：PENDING/DOING 且已过截止时间 */
    @SkipFactoryId
    List<ProFollowTask> selectOverdueForReminder();

    /** 批量标记逾期（仅 PENDING/DOING，避免覆盖已完成状态） */
    @SkipFactoryId
    int markOverdueByIds(@Param("followIds") List<Long> followIds);

    /** 逾期催办待办（无登录上下文，显式写 factory_id） */
    @SkipFactoryId
    int insertOverdueReminderTodo(@Param("factoryId") Long factoryId,
                                  @Param("userId") Long userId,
                                  @Param("title") String title,
                                  @Param("followId") Long followId,
                                  @Param("followCode") String followCode,
                                  @Param("deadline") Date deadline);

    /** 按执行人统计应做/按时/逾期 */
    List<Map<String, Object>> selectFollowStats(ProFollowTask query);

    /** 我的任务状态计数（移动端动态 tab 用） */
    List<Map<String, Object>> selectMyStatusCounts(@Param("userId") Long userId);
}
