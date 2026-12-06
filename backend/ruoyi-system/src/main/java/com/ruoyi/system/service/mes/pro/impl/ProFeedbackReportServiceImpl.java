package com.ruoyi.system.service.mes.pro.impl;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.system.domain.mes.pro.ProFeedbackReportQuery;
import com.ruoyi.system.domain.mes.pro.ProReportTemplate;
import com.ruoyi.system.domain.mes.pro.ProReportTemplateColumn;
import com.ruoyi.system.mapper.mes.pro.ProFeedbackReportMapper;
import com.ruoyi.system.service.mes.pro.IProFeedbackReportService;
import com.ruoyi.system.service.mes.pro.IProReportTemplateService;

/**
 * 报工报表 Service 实现
 *
 * @author qixiaoxia
 */
@Service
public class ProFeedbackReportServiceImpl implements IProFeedbackReportService
{
    private static final String PRINT_DAILY = "PRINT_DAILY";
    private static final String BAG_DAILY = "BAG_DAILY";
    private static final String ORDER_SUMMARY = "ORDER_SUMMARY";
    private static final String TYPE_EXT = "EXT";

    private static final BigDecimal MILLION = BigDecimal.valueOf(1000000);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Autowired
    private ProFeedbackReportMapper reportMapper;

    @Autowired
    private IProReportTemplateService templateService;

    @Override
    public Map<String, Object> query(ProFeedbackReportQuery query)
    {
        ProReportTemplate template = loadTemplate(query.getTemplateId());
        String reportType = resolveReportType(query, template);
        query.setReportType(reportType);
        if (!ORDER_SUMMARY.equals(reportType) && query.getProcessId() == null
                && template != null && template.getProcessId() != null)
        {
            query.setProcessId(template.getProcessId());
        }

        List<Map<String, Object>> rows;
        List<String> extColumns = new ArrayList<>();
        if (BAG_DAILY.equals(reportType))
        {
            rows = reportMapper.selectBagDaily(query);
            fillBagDaily(rows);
            extColumns = attachExtValues(rows);
        }
        else if (ORDER_SUMMARY.equals(reportType))
        {
            rows = reportMapper.selectOrderSummary(query);
            fillOrderSummary(rows);
        }
        else
        {
            rows = reportMapper.selectPrintDaily(query);
            fillPrintDaily(rows);
            extColumns = attachExtValues(rows);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reportType", reportType);
        result.put("rows", rows);
        result.put("extColumns", extColumns);
        return result;
    }

    @Override
    public void export(HttpServletResponse response, ProFeedbackReportQuery query) throws Exception
    {
        ProReportTemplate template = loadTemplate(query.getTemplateId());
        if (template == null)
        {
            throw new ServiceException("请选择报表模板");
        }
        Map<String, Object> result = query(query);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.get("rows");
        @SuppressWarnings("unchecked")
        List<String> extColumns = (List<String>) result.get("extColumns");
        List<ProReportTemplateColumn> columns = buildExportColumns(template, extColumns);

        try (XSSFWorkbook workbook = new XSSFWorkbook())
        {
            Sheet sheet = workbook.createSheet(template.getTemplateName());
            writeHeader(sheet, columns);
            writeRows(sheet, columns, rows);
            for (int i = 0; i < columns.size(); i++)
            {
                Integer width = columns.get(i).getWidth();
                sheet.setColumnWidth(i, (width == null ? 120 : width) * 256 / 6);
            }
            writeResponse(response, workbook, template.getTemplateName());
        }
    }

    // ── 报表类型 / 模板 ───────────────────────────────────────

    private ProReportTemplate loadTemplate(Long templateId)
    {
        if (templateId == null) return null;
        return templateService.selectProReportTemplateByTemplateId(templateId);
    }

    private String resolveReportType(ProFeedbackReportQuery query, ProReportTemplate template)
    {
        if (query.getReportType() != null && !query.getReportType().isBlank()) return query.getReportType();
        if (template != null && template.getReportType() != null && !template.getReportType().isBlank())
            return template.getReportType();
        return PRINT_DAILY;
    }

    // ── 印刷日报 ────────────────────────────────────────────

    private void fillPrintDaily(List<Map<String, Object>> rows)
    {
        for (Map<String, Object> row : rows)
        {
            BigDecimal input = dec(row.get("quantityInput"));
            BigDecimal ret = dec(row.get("quantityReturn"));
            BigDecimal actual = dec(row.get("actualMeters"));
            BigDecimal gram = dec(row.get("paperGram"));
            BigDecimal width = dec(row.get("paperWidth"));
            BigDecimal cut = dec(row.get("cutLength"));
            BigDecimal netInput = input.subtract(ret);

            BigDecimal theoretical = null;
            if (gram.signum() > 0 && width.signum() > 0)
            {
                theoretical = netInput.multiply(MILLION).divide(gram.multiply(width), 4, RoundingMode.HALF_UP);
            }
            BigDecimal bags = null;
            if (cut.signum() > 0)
            {
                bags = actual.multiply(THOUSAND).divide(cut, 2, RoundingMode.HALF_UP);
            }
            BigDecimal lossRate = null;
            BigDecimal lossKg = null;
            if (theoretical != null && theoretical.signum() > 0)
            {
                lossRate = theoretical.subtract(actual).divide(theoretical, 6, RoundingMode.HALF_UP);
            }
            if (theoretical != null && gram.signum() > 0 && width.signum() > 0)
            {
                lossKg = theoretical.subtract(actual).multiply(gram).multiply(width)
                        .divide(MILLION, 4, RoundingMode.HALF_UP);
            }
            row.put("theoreticalMeters", scale(theoretical, 4));
            row.put("theoreticalBags", scale(bags, 2));
            row.put("lossRate", lossRate);
            row.put("lossKg", scale(lossKg, 4));
        }
        fillPersonalTotal(rows);
    }

    /** 个人合计：同日期 + 同机台 + 同班组人员的实际下机米数合计 */
    private void fillPersonalTotal(List<Map<String, Object>> rows)
    {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Map<String, Object> row : rows)
        {
            String key = str(row.get("statDate")) + "|" + str(row.get("workstationId")) + "|" + str(row.get("teamMembers"));
            totals.merge(key, dec(row.get("actualMeters")), BigDecimal::add);
        }
        for (Map<String, Object> row : rows)
        {
            String key = str(row.get("statDate")) + "|" + str(row.get("workstationId")) + "|" + str(row.get("teamMembers"));
            row.put("personalTotal", scale(totals.get(key), 2));
        }
    }

    // ── 制袋日报 ────────────────────────────────────────────

    private void fillBagDaily(List<Map<String, Object>> rows)
    {
        for (Map<String, Object> row : rows)
        {
            BigDecimal input = dec(row.get("quantityInput"));
            BigDecimal gram = dec(row.get("paperGram"));
            BigDecimal width = dec(row.get("paperWidth"));
            BigDecimal cut = dec(row.get("cutLength"));
            BigDecimal orderQty = dec(row.get("orderQty"));
            BigDecimal actual = dec(row.get("actualQty"));

            BigDecimal meters = null;
            if (gram.signum() > 0 && width.signum() > 0)
            {
                meters = input.multiply(MILLION).divide(gram.multiply(width), 2, RoundingMode.HALF_UP);
            }
            BigDecimal theoretical = null;
            if (meters != null && cut.signum() > 0)
            {
                theoretical = meters.multiply(THOUSAND).divide(cut, 2, RoundingMode.HALF_UP);
            }
            BigDecimal over = orderQty.signum() > 0 ? actual.subtract(orderQty) : null;

            row.put("inputMeters", meters);
            row.put("theoreticalQty", theoretical);
            row.put("overQty", scale(over, 2));
        }
        fillDayTotal(rows);
    }

    /** 一天合计：同日期 + 同机台的下机数量合计 */
    private void fillDayTotal(List<Map<String, Object>> rows)
    {
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Map<String, Object> row : rows)
        {
            String key = str(row.get("statDate")) + "|" + str(row.get("workstationId"));
            totals.merge(key, dec(row.get("actualQty")), BigDecimal::add);
        }
        for (Map<String, Object> row : rows)
        {
            String key = str(row.get("statDate")) + "|" + str(row.get("workstationId"));
            row.put("dayTotal", scale(totals.get(key), 2));
        }
    }

    // ── 总表 ────────────────────────────────────────────────

    private void fillOrderSummary(List<Map<String, Object>> rows)
    {
        List<Long> workorderIds = rows.stream()
                .map(r -> toLong(r.get("workorderId")))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, BigDecimal> inboundMap = new HashMap<>();
        if (!workorderIds.isEmpty())
        {
            for (Map<String, Object> item : reportMapper.selectInboundByWorkorders(workorderIds))
            {
                Long workorderId = toLong(item.get("workorderId"));
                if (workorderId != null) inboundMap.put(workorderId, dec(item.get("inboundQty")));
            }
        }
        for (Map<String, Object> row : rows)
        {
            BigDecimal orderQty = dec(row.get("orderQty"));
            BigDecimal printMeters = dec(row.get("printMeters"));
            BigDecimal printInputKg = dec(row.get("printInputKg"));
            BigDecimal cut = dec(row.get("cutLength"));
            BigDecimal lossRate = dec(row.get("bagLossRate"));
            BigDecimal actualBagQty = dec(row.get("actualBagQty"));
            BigDecimal inbound = inboundMap.getOrDefault(toLong(row.get("workorderId")), BigDecimal.ZERO);

            BigDecimal theoreticalBags = null;
            if (cut.signum() > 0)
            {
                theoreticalBags = printMeters.multiply(THOUSAND).divide(cut, 2, RoundingMode.HALF_UP);
            }
            BigDecimal expectedQty = null;
            if (theoreticalBags != null)
            {
                expectedQty = theoreticalBags.subtract(
                        orderQty.multiply(lossRate).divide(HUNDRED, 4, RoundingMode.HALF_UP));
            }
            row.put("printInputTons", printInputKg.divide(THOUSAND, 4, RoundingMode.HALF_UP));
            row.put("theoreticalBags", scale(theoreticalBags, 2));
            row.put("expectedQty", scale(expectedQty, 2));
            row.put("overLossQty", expectedQty == null ? null : scale(actualBagQty.subtract(expectedQty), 2));
            row.put("actualInboundQty", inbound);
            row.put("inboundDiff", scale(inbound.subtract(actualBagQty), 2));
            row.put("completeFlag", "COMPLETED".equals(row.get("woStatus")) ? "是" : "否");
            String productionNo = str(row.get("productionNo"));
            row.put("flowSheet", productionNo != null && !productionNo.isBlank()
                    ? productionNo : str(row.get("workorderCode")));
        }
    }

    // ── 扩展属性自动追加 ─────────────────────────────────────

    private List<String> attachExtValues(List<Map<String, Object>> rows)
    {
        if (rows.isEmpty()) return Collections.emptyList();

        Map<Long, List<Map<String, Object>>> extByFeedback = new HashMap<>();
        Set<Long> allIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows)
        {
            allIds.addAll(parseIds(row.get("recordIds")));
        }
        if (!allIds.isEmpty())
        {
            for (Map<String, Object> ext : reportMapper.selectFeedbackExtValues(new ArrayList<>(allIds)))
            {
                Long feedbackId = toLong(ext.get("feedbackId"));
                if (feedbackId != null)
                {
                    extByFeedback.computeIfAbsent(feedbackId, k -> new ArrayList<>()).add(ext);
                }
            }
        }

        Set<String> extNames = new LinkedHashSet<>();
        for (Map<String, Object> row : rows)
        {
            List<Long> ids = parseIds(row.remove("recordIds"));
            Map<String, List<Object>> valuesByParam = new LinkedHashMap<>();
            for (Long id : ids)
            {
                for (Map<String, Object> ext : extByFeedback.getOrDefault(id, Collections.emptyList()))
                {
                    valuesByParam.computeIfAbsent(str(ext.get("paramName")), k -> new ArrayList<>())
                            .add(ext.get("actualValue"));
                }
            }
            Map<String, Object> extValues = new LinkedHashMap<>();
            valuesByParam.forEach((name, values) -> extValues.put(name, aggregateValues(values)));
            row.put("extValues", extValues);
            extNames.addAll(extValues.keySet());
        }
        return new ArrayList<>(extNames);
    }

    /** 同组多条报工的扩展属性：全数字求和，否则去重拼接 */
    private Object aggregateValues(List<Object> values)
    {
        List<String> cleaned = values.stream()
                .filter(Objects::nonNull)
                .map(v -> String.valueOf(v).trim())
                .filter(v -> !v.isEmpty())
                .collect(Collectors.toList());
        if (cleaned.isEmpty()) return "";
        if (cleaned.stream().allMatch(this::isNumeric))
        {
            BigDecimal sum = BigDecimal.ZERO;
            for (String v : cleaned) sum = sum.add(new BigDecimal(v));
            return sum.stripTrailingZeros().toPlainString();
        }
        return cleaned.stream().distinct().collect(Collectors.joining("、"));
    }

    private boolean isNumeric(String value)
    {
        try { new BigDecimal(value); return true; }
        catch (NumberFormatException e) { return false; }
    }

    private List<Long> parseIds(Object value)
    {
        if (value == null) return Collections.emptyList();
        List<Long> ids = new ArrayList<>();
        for (String segment : String.valueOf(value).split(","))
        {
            try { ids.add(Long.valueOf(segment.trim())); }
            catch (NumberFormatException ignored) { }
        }
        return ids;
    }

    // ── Excel 导出 ──────────────────────────────────────────

    private List<ProReportTemplateColumn> buildExportColumns(ProReportTemplate template, List<String> extColumns)
    {
        List<ProReportTemplateColumn> columns = template.getColumns().stream()
                .filter(c -> !"N".equalsIgnoreCase(c.getVisibleFlag()))
                .collect(Collectors.toList());
        Set<String> covered = columns.stream()
                .filter(c -> TYPE_EXT.equalsIgnoreCase(c.getColumnType()))
                .map(ProReportTemplateColumn::getExtParamName)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        for (String name : extColumns)
        {
            if (covered.contains(name)) continue;
            ProReportTemplateColumn column = new ProReportTemplateColumn();
            column.setColumnKey("ext:" + name);
            column.setColumnLabel(name);
            column.setColumnType(TYPE_EXT);
            column.setExtParamName(name);
            column.setAlign("center");
            column.setWidth(100);
            columns.add(column);
        }
        return columns;
    }

    private void writeHeader(Sheet sheet, List<ProReportTemplateColumn> columns)
    {
        Row header = sheet.createRow(0);
        for (int i = 0; i < columns.size(); i++)
        {
            header.createCell(i).setCellValue(columns.get(i).getColumnLabel());
        }
    }

    private void writeRows(Sheet sheet, List<ProReportTemplateColumn> columns, List<Map<String, Object>> rows)
    {
        for (int r = 0; r < rows.size(); r++)
        {
            Row row = sheet.createRow(r + 1);
            Map<String, Object> data = rows.get(r);
            for (int c = 0; c < columns.size(); c++)
            {
                Object value = cellValue(data, columns.get(c));
                Cell cell = row.createCell(c);
                if (value instanceof Number)
                {
                    cell.setCellValue(((Number) value).doubleValue());
                }
                else
                {
                    cell.setCellValue(value == null ? "" : String.valueOf(value));
                }
            }
        }
    }

    private Object cellValue(Map<String, Object> row, ProReportTemplateColumn column)
    {
        if (TYPE_EXT.equalsIgnoreCase(column.getColumnType()))
        {
            Object ext = row.get("extValues");
            return ext instanceof Map ? ((Map<?, ?>) ext).get(column.getExtParamName()) : null;
        }
        return row.get(column.getColumnKey());
    }

    private void writeResponse(HttpServletResponse response, XSSFWorkbook workbook, String templateName) throws IOException
    {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = templateName + "_" + DateUtils.dateTimeNow("yyyyMMddHHmmss") + ".xlsx";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + encoded);
        workbook.write(response.getOutputStream());
    }

    // ── 通用辅助 ──────────────────────────────────────────────

    private BigDecimal dec(Object value)
    {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        if (value instanceof Number) return new BigDecimal(value.toString());
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(text); }
        catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }

    private BigDecimal scale(BigDecimal value, int scale)
    {
        return value == null ? null : value.setScale(scale, RoundingMode.HALF_UP);
    }

    private Long toLong(Object value)
    {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).longValue();
        try { return Long.valueOf(String.valueOf(value)); }
        catch (NumberFormatException e) { return null; }
    }

    private String str(Object value)
    {
        return value == null ? null : String.valueOf(value);
    }
}
