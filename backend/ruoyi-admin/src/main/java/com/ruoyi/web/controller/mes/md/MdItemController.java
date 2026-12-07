package com.ruoyi.web.controller.mes.md;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import com.ruoyi.system.service.mes.md.IMdItemService;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.system.domain.mes.md.MdItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料产品Controller（factory_id 由 FactoryIdInterceptor 自动注入）
 *
 * @author qixiaoxia
 * @date 2026-06-10
 */
@RestController
@RequestMapping("/mes/md/item")
public class MdItemController extends BaseController
{
    @Autowired
    private IMdItemService mdItemService;

    @PreAuthorize("@ss.hasPermi('mes:md:item:query')")
    @GetMapping("/listAll")
    public AjaxResult listAll()
    {
        List<MdItem> list = mdItemService.selectMdItemAllEnabled();
        return AjaxResult.success(list);
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:list')")
    @GetMapping("/list")
    public TableDataInfo list(MdItem mdItem)
    {
        // 展开分类条件（内部会查一次库）必须在 startPage() 之前完成，
        // 否则 PageHelper 的分页参数会被这次查询消费，导致列表返回全量数据
        mdItemService.expandItemTypeFilter(mdItem);
        startPage();
        List<MdItem> list = mdItemService.selectMdItemList(mdItem);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:export')")
    @Log(title = "物料产品", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, MdItem mdItem)
    {
        List<MdItem> list = mdItemService.selectMdItemList(mdItem);
        ExcelUtil<MdItem> util = new ExcelUtil<MdItem>(MdItem.class);
        util.exportExcel(response, list, "物料数据");
    }

    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<MdItem> util = new ExcelUtil<MdItem>(MdItem.class);
        util.importTemplateExcel(response, "物料数据");
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:import')")
    @Log(title = "物料产品", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file, boolean updateSupport) throws Exception
    {
        ExcelUtil<MdItem> util = new ExcelUtil<MdItem>(MdItem.class);
        List<MdItem> itemList = util.importExcel(file.getInputStream());
        String message = mdItemService.importItem(itemList, updateSupport, getUsername());
        return AjaxResult.success(message);
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:query')")
    @GetMapping(value = "/{itemId}")
    public AjaxResult getInfo(@PathVariable("itemId") Long itemId)
    {
        return AjaxResult.success(mdItemService.selectMdItemById(itemId));
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:add')")
    @Log(title = "物料产品", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody MdItem mdItem)
    {
        if (!mdItemService.checkItemCodeUnique(mdItem))
        {
            return AjaxResult.error("物料编码已存在！");
        }
        return toAjax(mdItemService.insertMdItem(mdItem));
    }

    /**
     * 接单按规格建档：同规格命中直接复用，未命中以 SPU 新建 SKU 变体。
     */
    @PreAuthorize("@ss.hasPermi('mes:md:item:add')")
    @Log(title = "物料产品", businessType = BusinessType.INSERT)
    @PostMapping("/specVariant")
    public AjaxResult specVariant(@RequestBody MdItem spec)
    {
        return AjaxResult.success(mdItemService.findOrCreateSpecVariant(spec));
    }

    /**
     * 批量按规格建档：逐条命中复用/未命中新建，单次最多 500 条。
     * 部分失败不回滚已成功的，返回成功/失败明细供前端展示。
     */
    @PreAuthorize("@ss.hasPermi('mes:md:item:add')")
    @Log(title = "物料规格批量建档", businessType = BusinessType.INSERT)
    @PostMapping("/specVariant/batch")
    public AjaxResult specVariantBatch(@RequestBody List<MdItem> specs)
    {
        if (specs == null || specs.isEmpty())
        {
            return AjaxResult.error("请提交要生成的规格组合");
        }
        if (specs.size() > 500)
        {
            return AjaxResult.error("单次最多生成 500 个规格");
        }
        List<Map<String, Object>> rows = new ArrayList<>(specs.size());
        int success = 0;
        int failed = 0;
        for (MdItem spec : specs)
        {
            Map<String, Object> row = new HashMap<>();
            try
            {
                MdItem item = mdItemService.findOrCreateSpecVariant(spec);
                row.put("success", true);
                row.put("itemId", item.getItemId());
                row.put("itemCode", item.getItemCode());
                row.put("itemName", item.getItemName());
                row.put("specification", item.getSpecification());
                success++;
            }
            catch (Exception e)
            {
                row.put("success", false);
                row.put("specification", spec == null ? null : spec.getSpecification());
                row.put("message", e.getMessage());
                failed++;
            }
            rows.add(row);
        }
        Map<String, Object> summary = new HashMap<>();
        summary.put("total", specs.size());
        summary.put("success", success);
        summary.put("failed", failed);
        summary.put("items", rows);
        return AjaxResult.success(summary);
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:edit')")
    @Log(title = "物料产品", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody MdItem mdItem)
    {
        if (!mdItemService.checkItemCodeUnique(mdItem))
        {
            return AjaxResult.error("物料编码已存在！");
        }
        return toAjax(mdItemService.updateMdItem(mdItem));
    }

    @PreAuthorize("@ss.hasPermi('mes:md:item:remove')")
    @Log(title = "物料产品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{itemIds}")
    public AjaxResult remove(@PathVariable Long[] itemIds)
    {
        return toAjax(mdItemService.deleteMdItemByIds(itemIds));
    }
}
