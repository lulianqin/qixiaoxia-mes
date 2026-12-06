package com.ruoyi.system.mapper.mes.pro;

import java.util.List;
import com.ruoyi.system.domain.mes.pro.ProFollowRecord;

/**
 * 生产跟单记录 Mapper
 *
 * @author qixiaoxia
 */
public interface ProFollowRecordMapper
{
    List<ProFollowRecord> selectByFollowId(Long followId);

    ProFollowRecord selectProFollowRecordByRecordId(Long recordId);

    int insertProFollowRecord(ProFollowRecord record);

    int deleteByFollowIds(Long[] followIds);
}
