package com.ruoyi.system.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.ruoyi.system.service.mes.pro.IProFollowService;

/**
 * 生产跟单逾期扫描
 *
 * @author qixiaoxia
 */
@Component
public class ProFollowScheduler
{
    private static final Logger log = LoggerFactory.getLogger(ProFollowScheduler.class);

    @Autowired
    private IProFollowService proFollowService;

    @Scheduled(initialDelay = 60_000, fixedDelay = 300_000)
    public void scanOverdue()
    {
        try
        {
            int count = proFollowService.scanOverdue();
            if (count > 0)
            {
                log.info("生产跟单逾期扫描完成, 更新条数={}", count);
            }
        }
        catch (Exception e)
        {
            log.error("生产跟单逾期扫描失败", e);
        }
    }
}
