package com.ruoyi.system.service.mes.pro;

import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import com.ruoyi.system.domain.mes.pro.ProFeedbackReportQuery;

/**
 * 报工报表 Service
 *
 * @author qixiaoxia
 */
public interface IProFeedbackReportService
{
    /**
     * 查询报表：返回 rows + 自动追加的扩展属性列名 extColumns。
     */
    Map<String, Object> query(ProFeedbackReportQuery query);

    /** 导出 Excel（按模板列 + 自动追加扩展属性列） */
    void export(HttpServletResponse response, ProFeedbackReportQuery query) throws Exception;
}
