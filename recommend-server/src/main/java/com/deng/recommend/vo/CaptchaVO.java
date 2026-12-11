package com.deng.recommend.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 验证码视图。
 *
 * <p>图片以 data URI 形式返回，前端可直接作为 {@code <img src>} 使用，
 * 省去一次额外的图片请求与临时文件管理。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaVO {

    /** 验证码 ID：提交登录/注册时随表单回传 */
    private String captchaId;

    /** PNG 图片的 data URI（data:image/png;base64,...） */
    private String image;

    /** 有效期（秒），前端可据此提示「已过期，请刷新」 */
    private int expireSeconds;
}
