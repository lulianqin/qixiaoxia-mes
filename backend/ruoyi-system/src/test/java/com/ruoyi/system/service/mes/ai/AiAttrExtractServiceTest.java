package com.ruoyi.system.service.mes.ai;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.system.domain.mes.ai.AiAttrExtractRequest;
import com.ruoyi.system.domain.mes.md.MdItemTypeAttr;
import com.ruoyi.system.service.mes.ai.impl.AiAttrExtractService;
import com.ruoyi.system.service.mes.ai.impl.DeepSeekClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("生产属性 AI 抽取服务测试")
class AiAttrExtractServiceTest
{
    @Mock private DeepSeekClient deepSeekClient;
    @InjectMocks private AiAttrExtractService service;

    private MdItemTypeAttr attr(String code, String name, String widget, String unit, String optionsJson) {
        MdItemTypeAttr a = new MdItemTypeAttr();
        a.setAttrCode(code);
        a.setAttrName(name);
        a.setWidgetType(widget);
        a.setAttrUnit(unit);
        a.setOptionsJson(optionsJson);
        return a;
    }

    private AiAttrExtractRequest request(String remark, List<MdItemTypeAttr> attrs) {
        AiAttrExtractRequest req = new AiAttrExtractRequest();
        req.setRemark(remark);
        req.setAttrs(attrs);
        return req;
    }

    @Test
    @DisplayName("只保留原文可印证的白名单属性，编造项与非白名单项被丢弃")
    void should_drop_unverifiable_values_when_ai_returns_fabricated_data() {
        List<MdItemTypeAttr> attrs = Arrays.asList(
                attr("BAG_ROPE_SPEC", "绳料规格", "TEXT", null, null),
                attr("MATERIAL_GRAM", "材质克重", "NUMBER", "g", null),
                attr("BAG_BOTTOM_TYPE", "底板类型", "SELECT", null, "[\"白卡\",\"灰板\"]"),
                attr("LOSS_RATE", "损耗比率", "NUMBER", "%", null),
                attr("FAKE_TEXT", "捏造文本", "TEXT", null, null),
                attr("BOGUS_NUM", "捏造数值", "NUMBER", null, null));
        when(deepSeekClient.chat(any())).thenReturn(
                "{\"BAG_ROPE_SPEC\":\"2.5mm棉绳\",\"MATERIAL_GRAM\":120,\"BAG_BOTTOM_TYPE\":\"白卡\","
                        + "\"LOSS_RATE\":5,\"FAKE_TEXT\":\"凭空捏造\",\"BOGUS_NUM\":999}");

        Map<String, Object> result = service.extract(
                request("绳料规格：2.5mm棉绳，材质克重120g，底板类型：白卡", attrs));

        assertThat(result).containsOnlyKeys("BAG_ROPE_SPEC", "MATERIAL_GRAM", "BAG_BOTTOM_TYPE");
        assertThat(result.get("BAG_ROPE_SPEC")).isEqualTo("2.5mm棉绳");
        assertThat(result.get("MATERIAL_GRAM")).isEqualTo(new BigDecimal("120"));
        assertThat(result.get("BAG_BOTTOM_TYPE")).isEqualTo("白卡");
    }

    @Test
    @DisplayName("非白名单属性即使模型返回也不采纳")
    void should_ignore_attrs_outside_whitelist() {
        List<MdItemTypeAttr> attrs = Collections.singletonList(
                attr("LOSS_RATE", "损耗比率", "NUMBER", "%", null));

        Map<String, Object> result = service.extract(request("损耗比率5%", attrs));

        assertThat(result).isEmpty();
        verifyNoInteractions(deepSeekClient);
    }

    @Test
    @DisplayName("下拉选项不在原文出现时丢弃")
    void should_drop_select_option_when_option_not_in_source() {
        List<MdItemTypeAttr> attrs = Collections.singletonList(
                attr("BAG_BOTTOM_TYPE", "底板类型", "SELECT", null, "[\"白卡\",\"灰板\"]"));
        when(deepSeekClient.chat(any())).thenReturn("{\"BAG_BOTTOM_TYPE\":\"灰板\"}");

        Map<String, Object> result = service.extract(request("底板类型：白卡", attrs));

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("四段来源文本全空时不调用模型")
    void should_not_call_model_when_all_sources_blank() {
        List<MdItemTypeAttr> attrs = Collections.singletonList(
                attr("BAG_ROPE_SPEC", "绳料规格", "TEXT", null, null));

        Map<String, Object> result = service.extract(request("  ", attrs));

        assertThat(result).isEmpty();
        verifyNoInteractions(deepSeekClient);
    }
}
