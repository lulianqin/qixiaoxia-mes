package com.ruoyi.web.controller.mes.pro;

import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.system.domain.mes.pro.ProFollowRecord;
import com.ruoyi.system.domain.mes.pro.ProFollowRule;
import com.ruoyi.system.domain.mes.pro.ProFollowTask;
import com.ruoyi.system.service.mes.pro.IProFollowService;

/**
 * 生产跟单 Controller
 *
 * @author qixiaoxia
 */
@RestController
@RequestMapping("/mes/pro/follow")
public class ProFollowController extends BaseController
{
    @Autowired
    private IProFollowService proFollowService;

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProFollowTask query)
    {
        startPage();
        List<ProFollowTask> list = proFollowService.selectProFollowTaskList(query);
        return getDataTable(list);
    }

    /** 移动端：我的跟单任务 */
    @PreAuthorize("@ss.hasPermi('mes:pro:follow:list')")
    @GetMapping("/myList")
    public TableDataInfo myList(ProFollowTask query)
    {
        startPage();
        List<ProFollowTask> list = proFollowService.selectMyTaskList(query);
        return getDataTable(list);
    }

    /** 移动端：我的任务状态计数（动态 tab） */
    @PreAuthorize("@ss.hasPermi('mes:pro:follow:list')")
    @GetMapping("/mySummary")
    public AjaxResult mySummary()
    {
        return success(proFollowService.mySummary());
    }

    // ==================== 跟单规则配置 ====================

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:rule:list')")
    @GetMapping("/rule/list")
    public TableDataInfo ruleList(ProFollowRule query)
    {
        startPage();
        return getDataTable(proFollowService.selectRuleList(query));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:rule:list')")
    @GetMapping("/rule/{ruleId}")
    public AjaxResult ruleInfo(@PathVariable Long ruleId)
    {
        return success(proFollowService.selectRuleDetail(ruleId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:rule:add')")
    @Log(title = "跟单规则", businessType = BusinessType.INSERT)
    @PostMapping("/rule")
    public AjaxResult ruleAdd(@RequestBody ProFollowRule rule)
    {
        return toAjax(proFollowService.insertRule(rule));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:rule:edit')")
    @Log(title = "跟单规则", businessType = BusinessType.UPDATE)
    @PutMapping("/rule")
    public AjaxResult ruleEdit(@RequestBody ProFollowRule rule)
    {
        return toAjax(proFollowService.updateRule(rule));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:rule:remove')")
    @Log(title = "跟单规则", businessType = BusinessType.DELETE)
    @DeleteMapping("/rule/{ruleIds}")
    public AjaxResult ruleRemove(@PathVariable Long[] ruleIds)
    {
        return toAjax(proFollowService.deleteRules(ruleIds));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:query')")
    @GetMapping("/{followId}")
    public AjaxResult getInfo(@PathVariable Long followId)
    {
        return success(proFollowService.selectDetail(followId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:add')")
    @Log(title = "生产跟单", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody ProFollowTask task)
    {
        return toAjax(proFollowService.insertTask(task));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:edit')")
    @Log(title = "生产跟单", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProFollowTask task)
    {
        return toAjax(proFollowService.updateTask(task));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:edit')")
    @Log(title = "生产跟单执行", businessType = BusinessType.UPDATE)
    @PutMapping("/start/{followId}")
    public AjaxResult start(@PathVariable Long followId)
    {
        return toAjax(proFollowService.startTask(followId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:edit')")
    @Log(title = "生产跟单执行", businessType = BusinessType.UPDATE)
    @PutMapping("/skip/{followId}")
    public AjaxResult skip(@PathVariable Long followId, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return toAjax(proFollowService.skipTask(followId, reason));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:edit')")
    @Log(title = "生产跟单执行", businessType = BusinessType.UPDATE)
    @PostMapping("/submit")
    public AjaxResult submit(@RequestBody ProFollowRecord record)
    {
        return success(proFollowService.submit(record));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:remove')")
    @Log(title = "生产跟单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{followIds}")
    public AjaxResult remove(@PathVariable Long[] followIds)
    {
        return toAjax(proFollowService.deleteByIds(followIds));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:list')")
    @GetMapping("/stats")
    public AjaxResult stats(ProFollowTask query)
    {
        return success(proFollowService.stats(query));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:follow:export')")
    @Log(title = "生产跟单", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ProFollowTask query)
    {
        List<ProFollowTask> list = proFollowService.selectProFollowTaskList(query);
        ExcelUtil<ProFollowTask> util = new ExcelUtil<>(ProFollowTask.class);
        util.exportExcel(response, list, "生产跟单任务");
    }
}
