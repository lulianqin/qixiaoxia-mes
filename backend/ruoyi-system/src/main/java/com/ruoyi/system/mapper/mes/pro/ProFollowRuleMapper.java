package com.ruoyi.system.mapper.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProFollowRule;

/**
 * 生产跟单规则 Mapper
 *
 * @author qixiaoxia
 */
public interface ProFollowRuleMapper
{
    List<ProFollowRule> selectEnabledRules();

    ProFollowRule selectProFollowRuleByRuleId(Long ruleId);

    List<ProFollowRule> selectProFollowRuleList(ProFollowRule query);

    int insertProFollowRule(ProFollowRule rule);

    int updateProFollowRule(ProFollowRule rule);

    int deleteProFollowRuleByRuleIds(Long[] ruleIds);
}
