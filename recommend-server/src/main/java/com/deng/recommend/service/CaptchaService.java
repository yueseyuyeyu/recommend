package com.deng.recommend.service;

import com.deng.recommend.vo.CaptchaVO;

/**
 * 图形验证码服务。
 *
 * <p>用于登录与注册的人机校验：每次生成一个随机字符图片，绑定一个一次性 ID，
 * 服务端只保存答案与过期时间，客户端提交 ID + 输入值完成校验。
 */
public interface CaptchaService {

    /**
     * 生成一张新验证码。
     *
     * @return 验证码 ID、图片（data URI）与有效期
     */
    CaptchaVO generate();

    /**
     * 校验并消费验证码。
     *
     * <p>无论校验成功与否，该 ID 都会立即失效，防止同一张图片被反复试探。
     * 校验失败统一抛出 {@code BusinessException}（错误码 CAPTCHA_ERROR），
     * 不在提示里区分「不存在」和「输错了」，避免给爆破方额外信息。
     *
     * @param captchaId  生成时返回的 ID
     * @param captchaCode 用户输入的字符（大小写不敏感）
     */
    void verify(String captchaId, String captchaCode);
}
