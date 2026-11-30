package com.ruoyi.system.service.mes.md;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import com.ruoyi.system.domain.mes.md.MdItemType;
import com.ruoyi.system.mapper.mes.md.MdItemMapper;
import com.ruoyi.system.mapper.mes.md.MdItemTypeMapper;
import com.ruoyi.system.service.mes.md.impl.MdItemTypeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分类默认单位「父链继承」单元测试。
 * 验证逐字段取最近非空祖先值（与扩展属性继承同思路），以及实例模式不参与继承。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("分类默认单位继承")
class MdItemTypeServiceUnitTest {

    @Mock private MdItemTypeMapper mdItemTypeMapper;
    @Mock private MdItemMapper mdItemMapper;
    @InjectMocks private MdItemTypeServiceImpl service;

    private static final Long FACTORY_ID = 1L;
    private static final Long TYPE_ID = 300L;

    @BeforeEach
    void setUp() {
        MdItemType self = new MdItemType();
        self.setItemTypeId(TYPE_ID);
        self.setFactoryId(FACTORY_ID);
        self.setInstanceFlag("0");
        // lenient：typeId 无效的单测不会用到这个 stub
        lenient().when(mdItemTypeMapper.selectMdItemTypeById(TYPE_ID)).thenReturn(self);
    }

    private static MdItemType node(String main, String mainName, String aux, String auxName,
                                   String rate, String instanceFlag) {
        MdItemType t = new MdItemType();
        t.setDefaultUnitOfMeasure(main);
        t.setDefaultUnitName(mainName);
        t.setDefaultUnit2(aux);
        t.setDefaultUnit2Name(auxName);
        if (rate != null) t.setDefaultConversionRate(new BigDecimal(rate));
        t.setInstanceFlag(instanceFlag);
        return t;
    }

    @Test
    @DisplayName("子类全部留空时，继承父级直至顶级分类的默认单位与换算率")
    void shouldInheritFromNearestAncestor() {
        when(mdItemTypeMapper.selectAncestorUnitDefaults(FACTORY_ID, TYPE_ID)).thenReturn(Arrays.asList(
            node(null, null, null, null, null, "0"),                       // 本类：全空
            node("KG", "千克", null, null, null, "1"),                     // 父级：只设主单位
            node("ROLL", "卷", "TON", "吨", "0.6970", "2")                 // 顶级：全套
        ));

        MdItemType eff = service.selectEffUnitDefaults(TYPE_ID);

        assertThat(eff.getDefaultUnitOfMeasure()).isEqualTo("KG");
        assertThat(eff.getDefaultUnitName()).isEqualTo("千克");
        assertThat(eff.getDefaultUnit2()).isEqualTo("TON");
        assertThat(eff.getDefaultUnit2Name()).isEqualTo("吨");
        assertThat(eff.getDefaultConversionRate()).isEqualByComparingTo("0.6970");
        // 实例模式不参与继承，只认本类
        assertThat(eff.getInstanceFlag()).isEqualTo("0");
    }

    @Test
    @DisplayName("子类显式设置的字段覆盖父级，其余字段继续继承")
    void shouldOverrideOnlyConfiguredFields() {
        when(mdItemTypeMapper.selectAncestorUnitDefaults(FACTORY_ID, TYPE_ID)).thenReturn(Arrays.asList(
            node("PCS", "个", null, null, null, "2"),
            node("ROLL", "卷", "TON", "吨", "0.6970", "1")
        ));

        MdItemType eff = service.selectEffUnitDefaults(TYPE_ID);

        assertThat(eff.getDefaultUnitOfMeasure()).isEqualTo("PCS");
        assertThat(eff.getDefaultUnitName()).isEqualTo("个");
        assertThat(eff.getDefaultUnit2()).isEqualTo("TON");
        assertThat(eff.getDefaultConversionRate()).isEqualByComparingTo("0.6970");
        assertThat(eff.getInstanceFlag()).isEqualTo("2");
    }

    @Test
    @DisplayName("整条分类链未配置默认单位时返回空值，不抛异常")
    void shouldReturnEmptyWhenNoDefaults() {
        when(mdItemTypeMapper.selectAncestorUnitDefaults(FACTORY_ID, TYPE_ID))
            .thenReturn(Collections.singletonList(node(null, null, null, null, null, null)));

        MdItemType eff = service.selectEffUnitDefaults(TYPE_ID);

        assertThat(eff.getDefaultUnitOfMeasure()).isNull();
        assertThat(eff.getDefaultUnit2()).isNull();
        assertThat(eff.getDefaultConversionRate()).isNull();
    }

    @Test
    @DisplayName("typeId 无效时不查库")
    void shouldSkipInvalidTypeId() {
        assertThat(service.selectEffUnitDefaults(null).getDefaultUnitOfMeasure()).isNull();
        verify(mdItemTypeMapper, org.mockito.Mockito.never()).selectAncestorUnitDefaults(
            org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}
