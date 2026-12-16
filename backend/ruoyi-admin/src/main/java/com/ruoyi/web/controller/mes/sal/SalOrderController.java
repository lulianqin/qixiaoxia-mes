package com.ruoyi.web.controller.mes.sal;

import java.io.IOException;
import java.util.LinkedHashMap;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.web.controller.mes.sal.export.SalOrderDocExporter;
import com.ruoyi.system.domain.mes.pro.ProWorkorder;
import com.ruoyi.system.domain.mes.sal.SalOrder;
import com.ruoyi.system.domain.mes.sal.SalOrderCreateRequest;
import com.ruoyi.system.domain.mes.sal.SalOrderToWorkorderRequest;
import com.ruoyi.system.service.mes.sal.ISalOrderService;
import com.ruoyi.system.service.mes.pro.IProWorkorderService;
import com.ruoyi.system.service.mes.sys.ISysSyncTaskService;
import com.ruoyi.system.domain.mes.sal.dto.SalOrderAcceptRequest;
import com.ruoyi.system.domain.mes.sal.dto.SalOrderChangeStatusRequest;
import com.ruoyi.system.domain.mes.sal.dto.SalOrderRejectRequest;

/**
 * 销售订单Controller（factory_id 由 FactoryIdInterceptor 自动注入）
 *
 * @author qixiaoxia
 * @date 2026-07-15
 */
@RestController
@RequestMapping("/mes/sal/order")
public class SalOrderController extends BaseController
{
    @Autowired
    private ISalOrderService salOrderService;

    @Autowired
    private IProWorkorderService proWorkorderService;

    @Autowired
    private SalOrderDocExporter docExporter;

    @Autowired
    private ISysSyncTaskService syncTaskService;

    /**
     * 查询销售订单列表
     *
     * @param includeProgress 为 true 时批量回填生产进度（任务数量口径），仅列表页需要时传入
     */
    @PreAuthorize("@ss.hasPermi('mes:sal:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(SalOrder salOrder,
            @RequestParam(required = false, defaultValue = "false") boolean includeProgress)
    {
        startPage();
        List<SalOrder> list = salOrderService.selectSalOrderList(salOrder);
        if (includeProgress) salOrderService.enrichOrderProgress(list);
        return getDataTable(list);
    }

    /**
     * 销售订单下拉选项（任意登录用户可访问，供销售出库等页面跨域选择销售订单）
     */
    @GetMapping("/options")
    public TableDataInfo options(SalOrder salOrder)
    {
        startPage();
        List<SalOrder> list = salOrderService.selectSalOrderList(salOrder);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:list')")
    @GetMapping("/listAll")
    public AjaxResult listAll()
    {
        return AjaxResult.success(salOrderService.selectAllConvertible());
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:export')")
    @Log(title = "销售订单", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, SalOrder salOrder)
    {
        List<SalOrder> list = salOrderService.selectSalOrderList(salOrder);
        ExcelUtil<SalOrder> util = new ExcelUtil<SalOrder>(SalOrder.class);
        util.exportExcel(response, list, "销售订单数据");
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:exportDetail')")
    @Log(title = "销售订单明细PDF", businessType = BusinessType.EXPORT)
    @PostMapping("/exportPdf/{orderId}")
    public void exportPdf(@PathVariable("orderId") Long orderId, HttpServletResponse response) throws IOException
    {
        SalOrder detail = salOrderService.getDetail(orderId);
        if (detail == null) throw new ServiceException("销售订单不存在");
        FileUtils.setAttachmentResponseHeader(response, "销售订单_" + detail.getOrderCode() + ".pdf");
        response.setContentType("application/pdf");
        response.setCharacterEncoding("utf-8");
        try
        {
            docExporter.writePdf(detail, response.getOutputStream());
        }
        catch (Exception e)
        {
            throw new IOException("导出PDF失败", e);
        }
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:exportDetail')")
    @Log(title = "销售订单明细Excel", businessType = BusinessType.EXPORT)
    @PostMapping("/exportExcel/{orderId}")
    public void exportExcel(@PathVariable("orderId") Long orderId, HttpServletResponse response) throws IOException
    {
        SalOrder detail = salOrderService.getDetail(orderId);
        if (detail == null) throw new ServiceException("销售订单不存在");
        FileUtils.setAttachmentResponseHeader(response, "销售订单_" + detail.getOrderCode() + ".xlsx");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        try
        {
            docExporter.writeExcel(detail, response.getOutputStream());
        }
        catch (Exception e)
        {
            throw new IOException("导出Excel失败", e);
        }
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:query')")
    @GetMapping("/{orderId}")
    public AjaxResult getInfo(@PathVariable("orderId") Long orderId)
    {
        return AjaxResult.success(salOrderService.selectSalOrderByOrderId(orderId));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:query')")
    @GetMapping("/detail/{orderId}")
    public AjaxResult getDetail(@PathVariable("orderId") Long orderId)
    {
        SalOrder detail = salOrderService.getDetail(orderId);
        if (detail == null) return error("销售订单不存在");
        return AjaxResult.success(detail);
    }

    /**
     * 销售订单看板：订单详情 + 其下生产工单（富化工序进度）。
     * PC 销售订单详情看板页使用此聚合接口。
     */
    @PreAuthorize("@ss.hasPermi('mes:sal:order:query')")
    @GetMapping("/board/{orderId}")
    public AjaxResult board(@PathVariable("orderId") Long orderId)
    {
        SalOrder detail = salOrderService.getDetail(orderId);
        if (detail == null) return error("销售订单不存在");
        ProWorkorder query = new ProWorkorder();
        query.setSourceCode(detail.getOrderCode());
        List<ProWorkorder> workorders = proWorkorderService.selectProWorkorderList(query);
        proWorkorderService.enrichProgress(workorders);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", detail);
        result.put("workorders", workorders);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:add')")
    @Log(title = "销售订单", businessType = BusinessType.INSERT)
    @PostMapping("/createWithLines")
    public AjaxResult createWithLines(@RequestBody SalOrderCreateRequest req)
    {
        return AjaxResult.success(salOrderService.createWithLines(req));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:edit')")
    @Log(title = "销售订单", businessType = BusinessType.UPDATE)
    @PutMapping("/updateWithLines")
    public AjaxResult updateWithLines(@RequestBody SalOrderCreateRequest req)
    {
        return AjaxResult.success(salOrderService.updateWithLines(req));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:close')")
    @Log(title = "销售订单结单", businessType = BusinessType.UPDATE)
    @PutMapping("/close/{orderId}")
    public AjaxResult close(@PathVariable("orderId") Long orderId)
    {
        return toAjax(salOrderService.closeOrder(orderId));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:cancel')")
    @Log(title = "销售订单取消", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{orderId}")
    public AjaxResult cancel(@PathVariable("orderId") Long orderId,
            @RequestParam(value = "reason", required = false) String reason)
    {
        if (reason == null || reason.trim().isEmpty())
        {
            return AjaxResult.error("请填写取消原因");
        }
        return toAjax(salOrderService.cancelOrder(orderId, reason));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:accept')")
    @Log(title = "销售订单接单", businessType = BusinessType.UPDATE)
    @PutMapping("/accept/{orderId}")
    public AjaxResult accept(@PathVariable("orderId") Long orderId,
            @RequestBody(required = false) SalOrderAcceptRequest req)
    {
        Long taskId = salOrderService.acceptOrderWithSync(orderId, req);
        if (taskId != null) syncTaskService.dispatch(taskId);
        return AjaxResult.success(taskId);
    }

    /** 接单默认关联：按已记录的两系统映射回填 MES 客户/产品 */
    @PreAuthorize("@ss.hasPermi('mes:sal:order:accept')")
    @GetMapping("/acceptDefaults/{orderId}")
    public AjaxResult acceptDefaults(@PathVariable("orderId") Long orderId)
    {
        return AjaxResult.success(salOrderService.buildAcceptDefaults(orderId));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:reject')")
    @Log(title = "销售订单打回", businessType = BusinessType.UPDATE)
    @PutMapping("/reject/{orderId}")
    public AjaxResult reject(@PathVariable("orderId") Long orderId,
            @RequestBody SalOrderRejectRequest req)
    {
        Long taskId = salOrderService.rejectOrder(orderId, req.getReason());
        if (taskId != null) syncTaskService.dispatch(taskId);
        return AjaxResult.success(taskId);
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:changeStatus')")
    @Log(title = "销售订单改状态", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody SalOrderChangeStatusRequest req)
    {
        return AjaxResult.success(salOrderService.changeStatus(
                req.getOrderId(), req.getTargetStatus(), req.getReason()));
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:workorder')")
    @Log(title = "销售订单转工单", businessType = BusinessType.INSERT)
    @PostMapping("/toWorkorder")
    public AjaxResult toWorkorder(@RequestBody SalOrderToWorkorderRequest req)
    {
        ProWorkorder wo = salOrderService.toWorkorder(req);
        return AjaxResult.success(wo);
    }

    @PreAuthorize("@ss.hasPermi('mes:sal:order:remove')")
    @Log(title = "销售订单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{orderIds}")
    public AjaxResult remove(@PathVariable Long[] orderIds)
    {
        return toAjax(salOrderService.deleteSalOrderByOrderIds(orderIds));
    }
}
