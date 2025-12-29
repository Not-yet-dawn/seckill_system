package com.wsj.seckill.auth.service.impl;

import com.wsj.seckill.auth.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 邮箱服务实现类
 */
@Service
@Slf4j
public class EmailServiceImpl implements EmailService {
    
    private final JavaMailSender mailSender;
    private final StringRedisTemplate redisTemplate;
    
    @Value("${mail.from:noreply@yourdomain.com}")
    private String from;
    
    @Value("${mail.from-name:秒杀系统}")
    private String fromName;
    
    public EmailServiceImpl(JavaMailSender mailSender, StringRedisTemplate redisTemplate) {
        this.mailSender = mailSender;
        this.redisTemplate = redisTemplate;
    }
    
    private static final String EMAIL_CODE_PREFIX = "email:code:";
    private static final int CODE_EXPIRE_MINUTES = 5;
    private static final int CODE_LENGTH = 6;
    
    @Override
    public boolean sendVerificationCode(String email) {
        try {
            // 生成6位随机验证码
            String code = generateRandomCode(CODE_LENGTH);
            
            // 存储验证码到Redis，5分钟后过期
            redisTemplate.opsForValue().set(EMAIL_CODE_PREFIX + email, code, CODE_EXPIRE_MINUTES, TimeUnit.MINUTES);
            
            log.info("Generating verification code for {}: {}", email, code);

            // 异步发送邮件，不阻塞主线程
            CompletableFuture.runAsync(() -> {
                try {
                    log.info("Sending email to {}...", email);
                    SimpleMailMessage message = new SimpleMailMessage();
                    message.setFrom(fromName + "<" + from + ">");
                    message.setTo(email);
                    message.setSubject("验证平台 - 邮箱验证码");
                    message.setText("您好，您正在注册验证平台账号，您的验证码是：" + code + "，" + CODE_EXPIRE_MINUTES + "分钟内有效，请尽快输入验证码完成注册。");
                    
                    mailSender.send(message);
                    log.info("Email sent successfully to {}", email);
                } catch (Exception e) {
                    log.error("Failed to send email to {}", email, e);
                }
            });
            
            return true;
        } catch (Exception e) {
            log.error("Failed to process verification code for {}", email, e);
            return false;
        }
    }
    
    @Override
    public boolean verifyCode(String email, String code) {
        try {
            String key = EMAIL_CODE_PREFIX + email;
            String storedCode = redisTemplate.opsForValue().get(key);
            
            if (storedCode != null && storedCode.equals(code)) {
                // 验证成功后删除验证码
                redisTemplate.delete(key);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("Error verifying code for {}", email, e);
            return false;
        }
    }
    
    /**
     * 生成随机验证码
     * @param length 验证码长度
     * @return 验证码字符串
     */
    private String generateRandomCode(int length) {
        StringBuilder sb = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}