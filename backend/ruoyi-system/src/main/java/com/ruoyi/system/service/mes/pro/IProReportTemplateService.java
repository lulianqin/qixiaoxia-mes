package com.ruoyi.system.service.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProReportTemplate;

/**
 * 报工报表模板 Service
 *
 * @author qixiaoxia
 */
public interface IProReportTemplateService
{
    List<ProReportTemplate> selectProReportTemplateList(ProReportTemplate query);

    ProReportTemplate selectProReportTemplateByTemplateId(Long templateId);

    List<ProReportTemplate> selectEnabledTemplates(String reportType);

    int insertProReportTemplate(ProReportTemplate template);

    int updateProReportTemplate(ProReportTemplate template);

    int deleteProReportTemplateByTemplateIds(Long[] templateIds);
}
