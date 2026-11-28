package com.zcccode.initproject.utils;

import com.zcccode.initproject.constant.UserConstant;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * 邮箱验证码发送工具。
 */
@Slf4j
@Component
public class EmailUtil {

    @Resource
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail; // 把value填进fromEmail

    public void sendEmail(String targetEmail, String randomCode) {
        try {
            log.info("正在发送邮件 -> To: {}, Subject: {}", targetEmail, UserConstant.EMAIL_SUBJECT);
            SimpleMailMessage message = new SimpleMailMessage(); // 创建邮箱对象
            message.setFrom(fromEmail); // 将发件人邮箱填进message中
            message.setTo(targetEmail); // 收件人邮箱
            message.setSubject(UserConstant.EMAIL_SUBJECT); // 邮件标题
            message.setText("您的验证码为:" + randomCode + "(五分钟内有效)"); // 邮件正文
            mailSender.send(message); // 将邮件交给服务器，然后给客户端
            log.info("邮件发送成功"); // 日志
        } catch (Exception e) { // 失败日志
            log.error("邮件发送失败", e);
        }
    }
}
