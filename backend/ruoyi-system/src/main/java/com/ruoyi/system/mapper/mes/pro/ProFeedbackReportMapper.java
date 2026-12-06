package com.ruoyi.system.mapper.mes.pro;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.system.domain.mes.pro.ProFeedbackReportQuery;

/**
 * 报工报表查询 Mapper
 *
 * @author qixiaoxia
 */
public interface ProFeedbackReportMapper
{
    /** 印刷机台日报 */
    List<Map<String, Object>> selectPrintDaily(ProFeedbackReportQuery query);

    /** 制袋机台日报 */
    List<Map<String, Object>> selectBagDaily(ProFeedbackReportQuery query);

    /** 订单维度总表 */
    List<Map<String, Object>> selectOrderSummary(ProFeedbackReportQuery query);

    /** 指定报工记录的扩展属性值 */
    List<Map<String, Object>> selectFeedbackExtValues(@Param("recordIds") List<Long> recordIds);

    /** 按工单汇总已过账入库数量 */
    List<Map<String, Object>> selectInboundByWorkorders(@Param("workorderIds") List<Long> workorderIds);
}
