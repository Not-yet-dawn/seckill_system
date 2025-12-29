package com.wsj.seckill.auth.service;

/**
 * 邮箱服务接口
 */
public interface EmailService {
    
    /**
     * 发送验证码邮件
     * @param email 收件人邮箱
     * @return 发送结果
     */
    boolean sendVerificationCode(String email);
    
    /**
     * 验证邮箱验证码
     * @param email 邮箱
     * @param code 验证码
     * @return 验证结果
     */
    boolean verifyCode(String email, String code);
}