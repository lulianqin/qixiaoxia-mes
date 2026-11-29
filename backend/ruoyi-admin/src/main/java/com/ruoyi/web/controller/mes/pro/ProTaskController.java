package com.ruoyi.web.controller.mes.pro;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.framework.web.service.PermissionService;
import com.ruoyi.system.domain.mes.pro.ProConstants;
import com.ruoyi.system.domain.mes.pro.ProTask;
import com.ruoyi.system.service.mes.pro.IProTaskService;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.common.core.page.TableDataInfo;

/**
 * 生产任务/排产Controller
 *
 * @author qixiaoxia
 * @date 2026-06-20
 */
@RestController
@RequestMapping("/mes/pro/task")
public class ProTaskController extends BaseController
{
    @Autowired
    private IProTaskService proTaskService;

    @Autowired
    private PermissionService permissionService;

    @Autowired
    private com.ruoyi.system.service.mes.pro.IProWorkorderService proWorkorderService;

    @Autowired(required = false)
    private com.ruoyi.system.service.mes.sys.generator.AutoCodeGenerator autoCodeGenerator;

    @Autowired
    private com.ruoyi.system.service.mes.pro.IProQcBlockService qcBlockService;

    /**
     * 移动端开工：已下发/已停止 → 生产中。仅工单负责人/当前工序负责人（或管理员）可操作。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:start')")
    @Log(title = "移动端开工", businessType = BusinessType.UPDATE)
    @PutMapping("/mobileStart/{taskId}")
    public AjaxResult mobileStart(@PathVariable Long taskId)
    {
        ProTask task = proTaskService.selectProTaskByTaskId(taskId);
        if (task == null)
        {
            return error("任务不存在");
        }
        Long userId = SecurityUtils.getUserId();
        ProWorkorder wo = proWorkorderService.selectProWorkorderByWorkorderId(task.getWorkorderId());
        boolean allowed = SecurityUtils.isAdmin()
                || userId.equals(task.getLeaderId())
                || (wo != null && userId.equals(wo.getOwnerId()));
        if (!allowed)
        {
            return error("仅工单负责人或当前工序负责人可开工");
        }
        proTaskService.quickChangeStatus(taskId, "START");
        return success();
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProTask proTask)
    {
        startPage();
        List<ProTask> list = proTaskService.selectProTaskList(proTask);
        return getDataTable(list);
    }

    /**
     * 移动端待报工列表：仅厂内 PRODUCING 任务且工单处于 PREPARE/PRODUCING。
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @GetMapping("/reportableList")
    public TableDataInfo reportableList(ProTask proTask)
    {
        startPage();
        List<ProTask> list = proTaskService.selectReportableTaskList(proTask);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:query')")
    @GetMapping("/listAll")
    public AjaxResult listAll()
    {
        List<ProTask> list = proTaskService.selectAll();
        return success(list);
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:export')")
    @Log(title = "生产任务", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ProTask proTask)
    {
        List<ProTask> list = proTaskService.selectProTaskList(proTask);
        ExcelUtil<ProTask> util = new ExcelUtil<ProTask>(ProTask.class);
        util.exportExcel(response, list, "生产任务数据");
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:query')")
    @GetMapping("/progressByWorkorder/{workorderId}")
    public AjaxResult progressByWorkorder(@PathVariable Long workorderId)
    {
        return success(proTaskService.selectProcessProgressByWorkorder(workorderId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:query')")
    @GetMapping(value = "/{taskId}")
    public AjaxResult getInfo(@PathVariable("taskId") Long taskId)
    {
        return success(proTaskService.selectProTaskByTaskId(taskId));
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:add')")
    @Log(title = "生产任务", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody ProTask proTask)
    {
        // 自动生成任务编码（与 ktg-mes 一致）
        if (proTask.getTaskCode() == null || proTask.getTaskCode().isEmpty())
        {
            if (autoCodeGenerator != null)
            {
                try { proTask.setTaskCode(autoCodeGenerator.genSerialCode("TASK_CODE", null)); }
                catch (Exception e) { proTask.setTaskCode("TASK" + System.currentTimeMillis()); }
            }
            else
            {
                proTask.setTaskCode("TASK" + System.currentTimeMillis());
            }
        }
        // 校验
        if (proTask.getQuantity() != null && proTask.getQuantity().compareTo(java.math.BigDecimal.ZERO) <= 0)
            return error("排产数量必须大于0！");
        // 机台必填：厂内工序排产必须落到具体工作站；外协 VENDOR 与免机台 NO_WS 占位(id=0)均不占厂内机台
        if (!isVendorPlaceholder(proTask) && !isNoWorkstationPlaceholder(proTask)
                && (proTask.getWorkstationId() == null || proTask.getWorkstationId() <= 0))
            return error("请选择机台");
        if (proTask.getDuration() != null && proTask.getDuration() <= 0)
            proTask.setDuration(1);
        proTaskService.insertProTask(proTask);
        return success(proTask);
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:edit')")
    @Log(title = "生产任务", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProTask proTask)
    {
        // 机台校验：传了机台则必须是真实工作站(>0)；外协 VENDOR 占位(id=0)放行（前端编辑外协任务会携带 VENDOR 快照）。
        // id=null 表示部分更新不改机台列，照旧放行
        Long workstationId = proTask.getWorkstationId();
        if (workstationId != null && workstationId <= 0 && !isVendorPlaceholder(proTask)
                && !isNoWorkstationPlaceholder(proTask))
            return error("请选择机台");
        return toAjax(proTaskService.updateProTask(proTask));
    }

    /**
     * 外协虚拟工作站占位：workstation_code='VENDOR'（与下发/报工/开工等机台闸门口径一致，见 ProConstants.WS_CODE_VENDOR）
     */
    private boolean isVendorPlaceholder(ProTask proTask)
    {
        return ProConstants.WS_CODE_VENDOR.equals(proTask.getWorkstationCode());
    }

    /** 免机台占位：need_workstation='0' 或 workstation_code='NO_WS'，与外协 VENDOR 严格区分 */
    private boolean isNoWorkstationPlaceholder(ProTask proTask)
    {
        return ProConstants.isNoWorkstationTask(proTask);
    }

    /**
     * 下发排产任务：NORMAL/PREPARE → DISPATCHED（已下发待开工）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:dispatch')")
    @Log(title = "生产任务下发", businessType = BusinessType.UPDATE)
    @PutMapping("/dispatch/{taskId}")
    public AjaxResult dispatch(@PathVariable Long taskId)
    {
        proTaskService.dispatchTask(taskId);
        return success();
    }

    /**
     * 完成任务：PRODUCING → COMPLETED（末工序完成时自动检查工单完工）
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:complete')")
    @Log(title = "生产任务完成", businessType = BusinessType.UPDATE)
    @PutMapping("/complete/{taskId}")
    public AjaxResult complete(@PathVariable Long taskId)
    {
        proTaskService.completeTask(taskId);
        return success();
    }

    /**
     * 取消任务：非终态 → CANCEL
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:cancel')")
    @Log(title = "生产任务取消", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{taskId}")
    public AjaxResult cancel(@PathVariable Long taskId)
    {
        proTaskService.cancelTask(taskId);
        return success();
    }

    /**
     * 工序快捷状态：START-开始, PAUSE-停止, COMPLETE-完成。
     * 弱流程记录：不校验机台/负责人/质检，直接记录状态与时间。
     */
    @Log(title = "工序快捷状态", businessType = BusinessType.UPDATE)
    @PutMapping("/quickStatus/{taskId}")
    public AjaxResult quickStatus(@PathVariable Long taskId, @RequestParam("action") String action)
    {
        // START/PAUSE 与 COMPLETE 分属独立权限，需按 action 动态校验
        String permission;
        if ("COMPLETE".equals(action))
        {
            permission = "mes:pro:task:complete";
        }
        else if ("START".equals(action) || "PAUSE".equals(action))
        {
            permission = "mes:pro:task:start";
        }
        else
        {
            throw new ServiceException("不支持的工序操作：" + action);
        }
        if (!permissionService.hasPermi(permission))
        {
            throw new ServiceException("没有权限，请联系管理员授权", 403);
        }
        proTaskService.quickChangeStatus(taskId, action);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('mes:pro:task:remove')")
    @Log(title = "生产任务", businessType = BusinessType.DELETE)
    @DeleteMapping("/{taskIds}")
    public AjaxResult remove(@PathVariable Long[] taskIds)
    {
        return toAjax(proTaskService.deleteProTaskByTaskIds(taskIds));
    }

    /**
     * 质检不合格拦截授权放行：留痕 + 关闭拦截待办（理由至少 2 个字符）
     * 放行身份由服务校验：工序负责人、工单负责人或 admin
     */
    @Log(title = "质检拦截放行", businessType = BusinessType.UPDATE)
    @PutMapping("/releaseQcBlock/{taskId}")
    public AjaxResult releaseQcBlock(@PathVariable("taskId") Long taskId,
                                     @RequestParam("reason") String reason)
    {
        qcBlockService.release(taskId, reason);
        return success();
    }

    /**
     * 批量查询任务质检锁态（PC 放行工作台用，单次最多 100 个任务）
     *
     * @return key=任务ID字符串，value={blocked:boolean, reason:string}
     */
    @PreAuthorize("@ss.hasPermi('mes:pro:task:list')")
    @PostMapping("/qcBlockState")
    public AjaxResult qcBlockState(@RequestBody List<Long> taskIds)
    {
        return success(qcBlockService.qcBlockState(taskIds));
    }
}
