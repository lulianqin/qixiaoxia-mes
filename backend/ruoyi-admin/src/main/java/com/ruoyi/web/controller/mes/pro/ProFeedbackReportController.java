package com.ruoyi.web.controller.mes.pro;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.system.domain.mes.pro.ProFeedbackReportQuery;
import com.ruoyi.system.service.mes.pro.IProFeedbackReportService;

/**
 * 报工报表 Controller
 *
 * @author qixiaoxia
 */
@RestController
@RequestMapping("/mes/pro/feedbackReport")
public class ProFeedbackReportController extends BaseController
{
    @Autowired
    private IProFeedbackReportService reportService;

    /**
     * 报表数据：PRINT_DAILY 印刷日报 / BAG_DAILY 制袋日报 / ORDER_SUMMARY 总表
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:feedbackReport:list')")
    @GetMapping("/data")
    public AjaxResult data(ProFeedbackReportQuery query)
    {
        return success(reportService.query(query));
    }

    /** 导出 Excel（按模板列） */
    @PreAuthorize("@ss.hasPermi('mes:pro:feedbackReport:export')")
    @Log(title = "报工报表", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ProFeedbackReportQuery query) throws Exception
    {
        reportService.export(response, query);
    }
}
