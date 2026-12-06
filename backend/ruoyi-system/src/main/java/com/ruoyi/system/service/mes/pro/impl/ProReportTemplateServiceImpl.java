package com.ruoyi.system.service.mes.pro.impl;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.domain.mes.pro.ProReportTemplate;
import com.ruoyi.system.domain.mes.pro.ProReportTemplateColumn;
import com.ruoyi.system.mapper.mes.pro.ProReportTemplateColumnMapper;
import com.ruoyi.system.mapper.mes.pro.ProReportTemplateMapper;
import com.ruoyi.system.service.mes.pro.IProReportTemplateService;

/**
 * 报工报表模板 Service 实现
 *
 * @author qixiaoxia
 */
@Service
public class ProReportTemplateServiceImpl implements IProReportTemplateService
{
    @Autowired
    private ProReportTemplateMapper templateMapper;

    @Autowired
    private ProReportTemplateColumnMapper columnMapper;

    @Override
    public List<ProReportTemplate> selectProReportTemplateList(ProReportTemplate query)
    {
        return templateMapper.selectProReportTemplateList(query);
    }

    @Override
    public ProReportTemplate selectProReportTemplateByTemplateId(Long templateId)
    {
        ProReportTemplate template = templateMapper.selectProReportTemplateByTemplateId(templateId);
        if (template != null)
        {
            template.setColumns(columnMapper.selectColumnsByTemplateId(templateId));
        }
        return template;
    }

    @Override
    public List<ProReportTemplate> selectEnabledTemplates(String reportType)
    {
        return templateMapper.selectEnabledTemplates(reportType);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertProReportTemplate(ProReportTemplate template)
    {
        template.setCreateBy(SecurityUtils.getUsername());
        template.setCreateTime(new Date());
        if (template.getEnableFlag() == null) template.setEnableFlag("1");
        int rows = templateMapper.insertProReportTemplate(template);
        insertColumns(template);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateProReportTemplate(ProReportTemplate template)
    {
        template.setUpdateBy(SecurityUtils.getUsername());
        template.setUpdateTime(new Date());
        int rows = templateMapper.updateProReportTemplate(template);
        columnMapper.deleteColumnsByTemplateId(template.getTemplateId());
        insertColumns(template);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteProReportTemplateByTemplateIds(Long[] templateIds)
    {
        for (Long templateId : templateIds)
        {
            columnMapper.deleteColumnsByTemplateId(templateId);
        }
        return templateMapper.deleteProReportTemplateByTemplateIds(templateIds);
    }

    private void insertColumns(ProReportTemplate template)
    {
        List<ProReportTemplateColumn> columns = template.getColumns();
        if (columns == null || columns.isEmpty()) return;
        int order = 1;
        for (ProReportTemplateColumn column : columns)
        {
            column.setTemplateId(template.getTemplateId());
            if (column.getColumnType() == null) column.setColumnType("FIELD");
            if (column.getSummaryType() == null) column.setSummaryType("NONE");
            if (column.getAlign() == null) column.setAlign("center");
            if (column.getVisibleFlag() == null) column.setVisibleFlag("Y");
            if (!"EXT".equalsIgnoreCase(column.getColumnType()))
            {
                if (column.getColumnKey() == null || column.getColumnKey().isBlank())
                {
                    throw new ServiceException("内置字段列必须选择字段");
                }
            }
            else
            {
                if (column.getExtParamName() == null || column.getExtParamName().isBlank())
                {
                    throw new ServiceException("扩展属性列必须填写参数名称");
                }
                column.setColumnKey("ext:" + column.getExtParamName().trim());
            }
            column.setSortOrder(order++);
            column.setCreateBy(SecurityUtils.getUsername());
            column.setCreateTime(new Date());
            columnMapper.insertProReportTemplateColumn(column);
        }
    }
}
