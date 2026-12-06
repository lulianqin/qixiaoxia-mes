package com.ruoyi.system.mapper.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProReportTemplateColumn;

/**
 * 报工报表模板列 Mapper
 *
 * @author qixiaoxia
 */
public interface ProReportTemplateColumnMapper
{
    List<ProReportTemplateColumn> selectColumnsByTemplateId(Long templateId);

    int insertProReportTemplateColumn(ProReportTemplateColumn column);

    int deleteColumnsByTemplateId(Long templateId);
}
