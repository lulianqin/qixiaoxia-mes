package com.ruoyi.web.controller.mes.md;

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
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.system.domain.mes.md.MdItemSpecOption;
import com.ruoyi.system.domain.mes.md.SpecOptionBatchParam;
import com.ruoyi.system.service.mes.md.IMdItemSpecOptionService;

/**
 * 物料规格选项字典 Controller。
 * <p>权限复用分类扩展属性配置权限，避免为选项维护单独加菜单。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
@RestController
@RequestMapping("/mes/md/itemSpecOption")
public class MdItemSpecOptionController extends BaseController
{
    @Autowired
    private IMdItemSpecOptionService specOptionService;

    /** 查询某分类某属性的规格选项 */
    @PreAuthorize("@ss.hasPermi('mes:md:itemtype:attr')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam Long itemTypeId,
                           @RequestParam Long attrId,
                           @RequestParam(required = false) String enableFlag)
    {
        return AjaxResult.success(specOptionService.selectByTypeAndAttr(itemTypeId, attrId, enableFlag));
    }

    /** 批量保存选项（配置页整组提交） */
    @PreAuthorize("@ss.hasPermi('mes:md:itemtype:attr')")
    @Log(title = "物料规格选项", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public AjaxResult batch(@RequestBody SpecOptionBatchParam param)
    {
        return AjaxResult.success(specOptionService.saveBatch(param));
    }

    /** 新增单个选项 */
    @PreAuthorize("@ss.hasPermi('mes:md:itemtype:attr')")
    @Log(title = "物料规格选项", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody MdItemSpecOption option)
    {
        return toAjax(specOptionService.insertMdItemSpecOption(option));
    }

    /** 修改选项 */
    @PreAuthorize("@ss.hasPermi('mes:md:itemtype:attr')")
    @Log(title = "物料规格选项", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody MdItemSpecOption option)
    {
        return toAjax(specOptionService.updateMdItemSpecOption(option));
    }

    /** 删除选项 */
    @PreAuthorize("@ss.hasPermi('mes:md:itemtype:attr')")
    @Log(title = "物料规格选项", businessType = BusinessType.DELETE)
    @DeleteMapping("/{optionIds}")
    public AjaxResult remove(@PathVariable Long[] optionIds)
    {
        return toAjax(specOptionService.deleteByIds(optionIds));
    }
}
