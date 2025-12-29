package com.wsj.seckill.order.controller;

import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.order.service.CompensationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 补偿控制器：@RestController @RequestMapping("/compensation"), 定义 /trigger 手动补偿接口 (POST),
 * 需要管理员权限 (@PreAuthorize("hasRole('ADMIN')"))
 */
@RestController
@RequestMapping("/compensation")
public class CompensationController {
    
    @Autowired
    private CompensationService compensationService;
    
    /**
     * 手动触发补偿接口
     * @param orderNo 订单号（可选，为空则全量 PENDING 补偿）
     * @return 补偿结果
     */
    @PostMapping("/trigger")
    public ResultDTO<Integer> triggerCompensation(@RequestParam(required = false) String orderNo) {
        try {
            int count = compensationService.triggerCompensation(orderNo);
            return ResultDTO.<Integer>builder()
                    .data(count)
                    .msg("补偿任务已触发")
                    .build();
        } catch (Exception e) {
            return ResultDTO.<Integer>builder()
                    .code(500)
                    .msg("触发补偿失败: " + e.getMessage())
                    .build();
        }
    }
}