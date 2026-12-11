package com.deng.recommend.service.impl;

import com.deng.recommend.common.BusinessException;
import com.deng.recommend.common.ResultCode;
import com.deng.recommend.vo.CaptchaVO;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * 验证码服务单元测试。
 *
 * <p>覆盖：生成格式、正确/错误校验、大小写不敏感、一次性消费、过期与未知 ID。
 */
class CaptchaServiceImplTest {

    private static BusinessException catchBusinessException(ThrowingCallable callable) {
        Throwable throwable = catchThrowable(callable);
        assertThat(throwable).isInstanceOf(BusinessException.class);
        return (BusinessException) throwable;
    }

    @Test
    void generate_returnsIdAndPngDataUri() {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);

        CaptchaVO vo = service.generate();

        assertThat(vo.getCaptchaId()).isNotBlank().hasSize(32);
        assertThat(vo.getImage()).startsWith("data:image/png;base64,");
        assertThat(vo.getImage().length()).isGreaterThan(500);
        assertThat(vo.getExpireSeconds()).isEqualTo(300);
    }

    @Test
    void generate_producesDistinctIds() {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);

        assertThat(service.generate().getCaptchaId()).isNotEqualTo(service.generate().getCaptchaId());
    }

    @Test
    void verify_correctCode_passes() throws Exception {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);
        CaptchaVO vo = service.generate();
        String answer = codeOf(service, vo.getCaptchaId());

        service.verify(vo.getCaptchaId(), answer);
        // 没有异常即通过
    }

    @Test
    void verify_lowercaseCode_passes() throws Exception {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);
        CaptchaVO vo = service.generate();
        String answer = codeOf(service, vo.getCaptchaId());

        service.verify(vo.getCaptchaId(), answer.toLowerCase());
    }

    @Test
    void verify_wrongCode_throwsCaptchaError() throws Exception {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);
        CaptchaVO vo = service.generate();
        String answer = codeOf(service, vo.getCaptchaId());
        String wrong = "ZZZZ".equals(answer) ? "YYYY" : "ZZZZ";

        BusinessException ex = catchBusinessException(() -> service.verify(vo.getCaptchaId(), wrong));

        assertThat(ex.getCode()).isEqualTo(ResultCode.CAPTCHA_ERROR.getCode());
    }

    @Test
    void verify_sameIdIsConsumedOnce() throws Exception {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);
        CaptchaVO vo = service.generate();
        String answer = codeOf(service, vo.getCaptchaId());
        service.verify(vo.getCaptchaId(), answer);

        // 同一张图第二次提交，即使答案正确也必须失败（防重放）
        BusinessException ex = catchBusinessException(() -> service.verify(vo.getCaptchaId(), answer));

        assertThat(ex.getCode()).isEqualTo(ResultCode.CAPTCHA_ERROR.getCode());
    }

    @Test
    void verify_expired_throwsCaptchaError() throws Exception {
        // TTL 设为 0：生成即过期，用来模拟用户看了很久才提交
        CaptchaServiceImpl service = new CaptchaServiceImpl(0);
        CaptchaVO vo = service.generate();
        String answer = codeOf(service, vo.getCaptchaId());

        BusinessException ex = catchBusinessException(() -> service.verify(vo.getCaptchaId(), answer));

        assertThat(ex.getCode()).isEqualTo(ResultCode.CAPTCHA_ERROR.getCode());
    }

    @Test
    void verify_unknownId_throwsCaptchaError() {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);

        BusinessException ex = catchBusinessException(() -> service.verify("not-exist", "ABCD"));

        assertThat(ex.getCode()).isEqualTo(ResultCode.CAPTCHA_ERROR.getCode());
    }

    @Test
    void verify_nullInputs_throwsCaptchaError() {
        CaptchaServiceImpl service = new CaptchaServiceImpl(300);

        assertThat(catchBusinessException(() -> service.verify(null, "ABCD")).getCode())
                .isEqualTo(ResultCode.CAPTCHA_ERROR.getCode());
    }

    /**
     * 反射读取内部存储里的正确答案。
     *
     * <p>生产代码故意不暴露答案读取接口，测试只能从这里取——
     * 保持「答案只在服务端内存里」这一约束不被测试破坏。
     */
    @SuppressWarnings("unchecked")
    private static String codeOf(CaptchaServiceImpl service, String captchaId) throws Exception {
        Field storeField = CaptchaServiceImpl.class.getDeclaredField("store");
        storeField.setAccessible(true);
        Map<String, Object> store = (Map<String, Object>) storeField.get(service);
        Object entry = store.get(captchaId);
        assertThat(entry).as("验证码记录应存在").isNotNull();
        Method accessor = entry.getClass().getDeclaredMethod("code");
        accessor.setAccessible(true);
        return (String) accessor.invoke(entry);
    }
}
