package com.ruoyi.web.controller.mes.pro;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.system.domain.mes.pro.ProReportTemplate;
import com.ruoyi.system.service.mes.pro.IProReportTemplateService;

/**
 * 报工报表模板 Controller
 *
 * @author qixiaoxia
 */
@RestController
@RequestMapping("/mes/pro/reportTemplate")
public class ProReportTemplateController extends BaseController
{
    @Autowired
    private IProReportTemplateService templateService;

    /** 模板列表（配置页） */
    @PreAuthorize("@ss.hasPermi('mes:pro:reportTemplate:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProReportTemplate query)
    {
        startPage();
        List<ProReportTemplate> list = templateService.selectProReportTemplateList(query);
        return getDataTable(list);
    }

    /** 启用模板下拉（报工报表页） */
    @PreAuthorize("@ss.hasPermi('mes:pro:feedbackReport:list')")
    @GetMapping("/options")
    public AjaxResult options(@RequestParam(required = false) String reportType)
    {
        return success(templateService.selectEnabledTemplates(reportType));
    }

    /** 模板详情（含列配置） */
    @PreAuthorize("@ss.hasPermi('mes:pro:feedbackReport:list')")
    @GetMapping(value = "/{templateId}")
    public AjaxResult getInfo(@PathVariable Long templateId)
    {
        return success(templateService.selectProReportTemplateByTemplateId(templateId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:reportTemplate:add')")
    @Log(title = "报表模板", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody ProReportTemplate template)
    {
        return toAjax(templateService.insertProReportTemplate(template));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:reportTemplate:edit')")
    @Log(title = "报表模板", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProReportTemplate template)
    {
        return toAjax(templateService.updateProReportTemplate(template));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:reportTemplate:remove')")
    @Log(title = "报表模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{templateIds}")
    public AjaxResult remove(@PathVariable Long[] templateIds)
    {
        return toAjax(templateService.deleteProReportTemplateByTemplateIds(templateIds));
    }
}
