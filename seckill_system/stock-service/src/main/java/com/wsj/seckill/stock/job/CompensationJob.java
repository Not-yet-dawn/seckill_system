package com.wsj.seckill.stock.job;

import com.wsj.seckill.stock.service.CompensationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 补偿任务 Job：@Component @Scheduled(fixedDelay=60000), 调用 CompensationService.retryFailedCompensations
 * 处理失败的补偿任务
 */
@Component
@Slf4j
public class CompensationJob {

    @Autowired
    private CompensationService compensationService;

    /**
     * 每5分钟执行一次，处理失败的补偿任务
     */
    @Scheduled(fixedDelay = 300000)
    public void processFailedCompensations() {
        try {
            log.info("开始处理失败的补偿任务");
            int processedCount = compensationService.retryFailedCompensations(3); // 最多重试3次
            log.info("处理失败的补偿任务完成，共处理 {} 个任务", processedCount);
        } catch (Exception e) {
            log.error("处理失败的补偿任务时发生异常", e);
        }
    }
}