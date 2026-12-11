package com.deng.recommend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 登录请求。
 */
@Data
public class LoginRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 4, max = 20, message = "用户名长度须为 4-20 位")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度须为 6-32 位")
    private String password;

    /** 验证码 ID，由 GET /api/auth/captcha 下发 */
    @NotBlank(message = "请先获取验证码")
    private String captchaId;

    /** 用户输入的验证码字符，大小写不敏感 */
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;
}
