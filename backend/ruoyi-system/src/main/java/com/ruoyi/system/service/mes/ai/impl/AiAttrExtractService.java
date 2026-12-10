package com.ruoyi.system.service.mes.ai.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.mes.ai.AiAttrExtractRequest;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;

/**
 * 生产属性 AI 抽取：从印刷/包装/发货/备注原文中抽取生产属性值。
 *
 * <p>只做“原文搬运”，抽取结果还会按属性类型二次校验：
 * 文本必须能在原文中找到、数值必须出现在原文、下拉值必须属于可选值，
 * 校验不通过的一律丢弃，避免模型编造。
 *
 * @author qixiaoxia
 */
@Service
public class AiAttrExtractService {

    private static final Logger log = LoggerFactory.getLogger(AiAttrExtractService.class);
    private static final int MAX_ATTRS = 50;
    private static final int MAX_SOURCE_CHARS = 4000;
    private static final int MAX_VALUE_CHARS = 200;
    private static final Pattern NUMBER_PATTERN = Pattern.compile("-?\\d+(?:\\.\\d+)?");

    /** 仅这些生产属性允许从订单原文 AI 提取，其余属性必须人工填写 */
    private static final Set<String> EXTRACTABLE_ATTR_CODES = Set.of(
            "BAG_ROPE_SPEC", "BAG_MOUTH_TYPE", "BAG_BOTTOM_TYPE", "ORDER_MATERIAL", "MATERIAL_GRAM");

    private static final String SYSTEM_PROMPT = String.join("\n",
            "你是生产工单信息抽取助手，只做原文搬运，严禁编造、猜测、改写或补全。",
            "规则：",
            "1. 只从用户提供的【印刷要求】【包装要求】【发货要求】【备注】原文中抽取，原文没有的信息一律不输出。",
            "2. 输出必须是单个 JSON 对象：键为属性编码，值为抽取结果；不要输出解释，不要使用 markdown 代码块。",
            "3. TEXT/TEXTAREA 类型：原样复制原文中对应的文字片段，不改写、不翻译、不额外添加单位。",
            "   例：原文「门幅1200mm」，文本属性输出「1200mm」或原文中对应的完整文字片段。",
            "4. NUMBER 类型：只输出数值本身，不带单位、不带文字，且该数值必须在原文中出现，不要做单位或百分比换算。",
            "   数字必须与属性含义直接对应，且数字所在分句内必须出现该属性的名称、单位或同义表述",
            "   （如：克重/克/g、损耗/比率/%、重量/吨、门幅/宽/mm、版辊/周长）。",
            "   仅仅因为原文里有这个数字就填到某个属性，是不允许的；包装数量、箱规、纸箱尺寸、批次号、客户编号里的数字一律不要使用。",
            "   反例：「25个一调头，250个/箱，47*34*46.5cm」中的 25/250/47/34/46.5 不得用于损耗比率、订单重量、订单门幅、版辊周长。",
            "5. SELECT 类型：只能从【属性定义】给出的可选值中选一个，且该选项文字必须出现在原文中。",
            "   例：可选值 锯齿口/平口/翻口，原文写「平口」则输出「平口」；原文没有任何可选值文字则不输出该属性。",
            "6. MULTI_SELECT 类型：输出数组，数组元素只能来自给定的可选值，且每个元素都要在原文中出现。",
            "7. BOOL 类型：输出 true 或 false。",
            "8. 属性与原文对不上、或原文信息不明确时，直接不输出该属性，不要填写猜测值。");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private DeepSeekClient deepSeekClient;

    /**
     * 抽取生产属性。
     *
     * @return attrCode → 值；未提及或校验不通过的属性不会出现在结果中
     */
    public Map<String, Object> extract(AiAttrExtractRequest request) {
        if (request == null) {
            return Collections.emptyMap();
        }
        List<MdItemTypeAttr> attrs = filterAttrs(request.getAttrs());
        String sources = buildSources(request);
        if (attrs.isEmpty() || StringUtils.isEmpty(sources)) {
            return Collections.emptyMap();
        }
        Map<String, Object> raw = parseAnswer(deepSeekClient.chat(buildMessages(attrs, sources)));
        return sanitize(raw, attrs, sources);
    }

    /** 过滤可抽取的属性：仅保留白名单编码，且排除无法从文本提取的图片/附件类型 */
    private List<MdItemTypeAttr> filterAttrs(List<MdItemTypeAttr> attrs) {
        if (attrs == null || attrs.isEmpty()) {
            return Collections.emptyList();
        }
        return attrs.stream()
                .filter(a -> a != null && StringUtils.isNotBlank(a.getAttrCode()))
                .filter(a -> EXTRACTABLE_ATTR_CODES.contains(a.getAttrCode()))
                .filter(a -> !isUnsupported(widgetOf(a)))
                .limit(MAX_ATTRS)
                .collect(Collectors.toList());
    }

    private boolean isUnsupported(String widget) {
        return "IMAGE".equals(widget) || "FILE".equals(widget);
    }

    private String widgetOf(MdItemTypeAttr attr) {
        String widget = attr.getWidgetType();
        if (StringUtils.isBlank(widget)) {
            widget = attr.getAttrType();
        }
        return StringUtils.isBlank(widget) ? "TEXT" : widget;
    }

    private String buildSources(AiAttrExtractRequest request) {
        StringBuilder sb = new StringBuilder();
        appendSource(sb, "印刷要求", request.getPrintingReq());
        appendSource(sb, "包装要求", request.getPackageReq());
        appendSource(sb, "发货要求", request.getShippingReq());
        appendSource(sb, "备注", request.getRemark());
        String text = sb.toString().trim();
        return text.length() > MAX_SOURCE_CHARS ? text.substring(0, MAX_SOURCE_CHARS) : text;
    }

    private void appendSource(StringBuilder sb, String label, String value) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        sb.append('【').append(label).append('】').append('\n').append(value.trim()).append('\n');
    }

    private List<Map<String, String>> buildMessages(List<MdItemTypeAttr> attrs, String sources) {
        return List.of(
                Map.of("role", "system", "content", SYSTEM_PROMPT),
                Map.of("role", "user", "content", buildUserPrompt(attrs, sources)));
    }

    private String buildUserPrompt(List<MdItemTypeAttr> attrs, String sources) {
        StringBuilder sb = new StringBuilder("【属性定义】\n");
        for (MdItemTypeAttr attr : attrs) {
            sb.append("- ").append(attr.getAttrCode())
                    .append(" | ").append(StringUtils.nvl(attr.getAttrName(), ""))
                    .append(" | 单位:").append(StringUtils.isBlank(attr.getAttrUnit()) ? "无" : attr.getAttrUnit())
                    .append(" | 类型:").append(widgetOf(attr));
            List<String> options = optionsOf(attr);
            if (!options.isEmpty()) {
                sb.append(" | 可选值:").append(String.join("、", options));
            }
            sb.append('\n');
        }
        sb.append('\n').append(sources).append("\n请只输出 JSON 对象。");
        return sb.toString();
    }

    private List<String> optionsOf(MdItemTypeAttr attr) {
        if (StringUtils.isBlank(attr.getOptionsJson())) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(attr.getOptionsJson(), new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private Map<String, Object> parseAnswer(String answer) {
        if (StringUtils.isBlank(answer)) {
            return Collections.emptyMap();
        }
        int start = answer.indexOf('{');
        int end = answer.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(answer.substring(start, end + 1),
                    new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("AI 生产属性抽取返回非 JSON：{}", StringUtils.substring(answer, 0, 300));
            return Collections.emptyMap();
        }
    }

    /** 按属性类型 + 原文做二次校验，只保留能在原文中得到印证的值 */
    private Map<String, Object> sanitize(Map<String, Object> raw, List<MdItemTypeAttr> attrs, String sources) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (MdItemTypeAttr attr : attrs) {
            // 模型优先按 attrCode 返回；个别情况下按属性名返回，这里做兼容
            Object value = raw.containsKey(attr.getAttrCode())
                    ? raw.get(attr.getAttrCode()) : raw.get(attr.getAttrName());
            Object checked = checkValue(widgetOf(attr), value, optionsOf(attr), sources);
            if (checked != null) {
                result.put(attr.getAttrCode(), checked);
            }
        }
        return result;
    }

    private Object checkValue(String widget, Object value, List<String> options, String sources) {
        if (value == null) {
            return null;
        }
        switch (widget) {
            case "NUMBER":
                return checkNumber(value, sources);
            case "BOOL":
                return checkBool(value);
            case "SELECT":
                return checkSelect(value, options, sources);
            case "MULTI_SELECT":
                return checkMulti(value, options, sources);
            case "DATE":
                return null;
            default:
                return checkText(value, sources);
        }
    }

    private Object checkNumber(Object value, String sources) {
        if (value instanceof Boolean || value instanceof Collection) {
            return null;
        }
        try {
            // 兼容模型输出的千分位，如 1,200
            BigDecimal number = new BigDecimal(String.valueOf(value).replace(",", "").trim());
            return numberExists(sources, number) ? number : null;
        } catch (Exception e) {
            return null;
        }
    }

    private boolean numberExists(String sources, BigDecimal target) {
        Matcher matcher = NUMBER_PATTERN.matcher(sources);
        while (matcher.find()) {
            try {
                if (new BigDecimal(matcher.group()).compareTo(target) == 0) {
                    return true;
                }
            } catch (Exception ignored) {
                // 非法数字片段跳过
            }
        }
        return false;
    }

    private Object checkBool(Object value) {
        if (value instanceof Boolean) {
            return value;
        }
        String text = String.valueOf(value).trim();
        if ("true".equalsIgnoreCase(text) || "是".equals(text) || "1".equals(text)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(text) || "否".equals(text) || "0".equals(text)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private Object checkSelect(Object value, List<String> options, String sources) {
        String matched = matchOption(String.valueOf(value).trim(), options);
        if (matched == null || !normalizedContains(sources, matched)) {
            return null;
        }
        return matched;
    }

    private Object checkMulti(Object value, List<String> options, String sources) {
        if (!(value instanceof Collection)) {
            return null;
        }
        List<String> result = new ArrayList<>();
        for (Object item : (Collection<?>) value) {
            String matched = matchOption(String.valueOf(item).trim(), options);
            if (matched != null && !result.contains(matched) && normalizedContains(sources, matched)) {
                result.add(matched);
            }
        }
        return result.isEmpty() ? null : result;
    }

    private String matchOption(String value, List<String> options) {
        for (String option : options) {
            if (option.equals(value) || option.equalsIgnoreCase(value)) {
                return option;
            }
        }
        return null;
    }

    private Object checkText(Object value, String sources) {
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || text.length() > MAX_VALUE_CHARS || !normalizedContains(sources, text)) {
            return null;
        }
        return text;
    }

    /** 忽略空白（含全角空格）后再做包含判断，避免排版差异误杀 */
    private boolean normalizedContains(String source, String target) {
        return normalize(source).contains(normalize(target));
    }

    private String normalize(String value) {
        return value == null ? "" : value.replaceAll("[\\s\\u3000]", "");
    }
}
