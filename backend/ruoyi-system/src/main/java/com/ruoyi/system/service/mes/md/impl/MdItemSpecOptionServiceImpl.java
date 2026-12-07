package com.ruoyi.system.service.mes.md.impl;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.md.MdItemSpecOption;
import com.ruoyi.system.domain.mes.md.SpecOptionBatchParam;
import com.ruoyi.system.mapper.mes.md.MdItemSpecOptionMapper;
import com.ruoyi.system.service.mes.md.IMdItemSpecOptionService;

/**
 * 物料规格选项字典 Service 实现。
 *
 * @author qixiaoxia
 * @date 2026-12-07
 */
@Service
public class MdItemSpecOptionServiceImpl implements IMdItemSpecOptionService
{
    @Autowired
    private MdItemSpecOptionMapper specOptionMapper;

    @Override
    public List<MdItemSpecOption> selectByTypeAndAttr(Long itemTypeId, Long attrId, String enableFlag)
    {
        MdItemSpecOption q = new MdItemSpecOption();
        q.setFactoryId(SecurityUtils.getFactoryId());
        q.setItemTypeId(itemTypeId);
        q.setAttrId(attrId);
        q.setEnableFlag(enableFlag);
        return specOptionMapper.selectByTypeAndAttr(q);
    }

    /**
     * 批量保存：先按「分类+属性」清空，再按提交顺序写入。
     * 选项值去空白、去重、去空；新增选项不会生成任何物料。
     */
    @Override
    @Transactional
    public int saveBatch(SpecOptionBatchParam param)
    {
        if (param == null || param.getItemTypeId() == null || param.getAttrId() == null)
        {
            throw new ServiceException("请选择物料分类和规格属性");
        }
        Long factoryId = SecurityUtils.getFactoryId();
        MdItemSpecOption del = new MdItemSpecOption();
        del.setFactoryId(factoryId);
        del.setItemTypeId(param.getItemTypeId());
        del.setAttrId(param.getAttrId());
        specOptionMapper.deleteByTypeAndAttr(del);

        if (param.getOptions() == null || param.getOptions().isEmpty())
        {
            return 0;
        }
        Set<String> seen = new LinkedHashSet<>();
        String operName = SecurityUtils.getUsername();
        int rows = 0;
        int index = 0;
        for (MdItemSpecOption item : param.getOptions())
        {
            if (item == null || StringUtils.isEmpty(item.getOptionValue()))
            {
                continue;
            }
            String value = item.getOptionValue().trim();
            if (value.isEmpty() || !seen.add(value))
            {
                continue;
            }
            MdItemSpecOption option = new MdItemSpecOption();
            option.setFactoryId(factoryId);
            option.setItemTypeId(param.getItemTypeId());
            option.setAttrId(param.getAttrId());
            option.setOptionValue(value);
            option.setSortOrder(item.getSortOrder() != null ? item.getSortOrder() : index);
            option.setEnableFlag(StringUtils.isEmpty(item.getEnableFlag()) ? "1" : item.getEnableFlag());
            option.setRemark(item.getRemark());
            option.setCreateBy(operName);
            rows += specOptionMapper.insertMdItemSpecOption(option);
            index++;
        }
        return rows;
    }

    @Override
    public int insertMdItemSpecOption(MdItemSpecOption option)
    {
        if (option == null || option.getItemTypeId() == null || option.getAttrId() == null
            || StringUtils.isEmpty(option.getOptionValue()))
        {
            throw new ServiceException("规格选项值不能为空");
        }
        option.setFactoryId(SecurityUtils.getFactoryId());
        option.setOptionValue(option.getOptionValue().trim());
        if (StringUtils.isEmpty(option.getEnableFlag())) option.setEnableFlag("1");
        if (option.getSortOrder() == null) option.setSortOrder(0);
        option.setCreateBy(SecurityUtils.getUsername());
        return specOptionMapper.insertMdItemSpecOption(option);
    }

    @Override
    public int updateMdItemSpecOption(MdItemSpecOption option)
    {
        if (option == null || option.getOptionId() == null)
        {
            throw new ServiceException("选项ID不能为空");
        }
        option.setFactoryId(SecurityUtils.getFactoryId());
        if (option.getOptionValue() != null) option.setOptionValue(option.getOptionValue().trim());
        option.setUpdateBy(SecurityUtils.getUsername());
        return specOptionMapper.updateMdItemSpecOption(option);
    }

    @Override
    public int deleteByIds(Long[] optionIds)
    {
        if (optionIds == null || optionIds.length == 0)
        {
            return 0;
        }
        return specOptionMapper.deleteByIds(SecurityUtils.getFactoryId(), optionIds);
    }
}
