package com.deng.recommend.service.impl;

import com.deng.recommend.common.BusinessException;
import com.deng.recommend.common.ResultCode;
import com.deng.recommend.service.CaptchaService;
import com.deng.recommend.vo.CaptchaVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 图形验证码的内存实现。
 *
 * <p><b>为什么存内存</b>：本项目未引入 Redis，验证码生命周期只有几分钟、
 * 丢失后重取即可，不需要持久化；与登录限流（{@code LoginAttemptServiceImpl}）
 * 的内存策略保持一致，避免为一个小功能引入额外中间件。
 *
 * <p><b>安全要点</b>：
 * <ul>
 *   <li>一次性消费：校验时先 {@code remove} 再比对，同一张图只能试一次，
 *       杜绝「固定一张图反复爆破密码」。</li>
 *   <li>字符集剔除易混淆字符（I/O/0/1/L），降低正常用户输错率。</li>
 *   <li>大小写不敏感，避免因键盘大小写状态导致的无谓失败。</li>
 *   <li>内存有界：条目超上限时先清过期项，仍超则整体清空——
 *       代价是部分用户需要重取验证码，远好于 OOM。</li>
 * </ul>
 */
@Slf4j
@Service
public class CaptchaServiceImpl implements CaptchaService {

    /** 图片尺寸：120x40 足够 4 位字符，也适配表单行高 */
    private static final int WIDTH = 120;

    private static final int HEIGHT = 40;

    /** 字符数 */
    private static final int CODE_LENGTH = 4;

    /** 字符集：去掉 I、O、0、1、L 等易混淆字符 */
    private static final String CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

    /** 条目上限，超过先清过期、再整体清空 */
    private static final int MAX_ENTRIES = 10_000;

    /** 干扰线数量 */
    private static final int NOISE_LINES = 6;

    /** 噪点数量 */
    private static final int NOISE_DOTS = 40;

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    private final SecureRandom random = new SecureRandom();

    /** 有效期（秒），可通过 security.captcha.ttl-seconds 调整 */
    private final long ttlSeconds;

    public CaptchaServiceImpl(@Value("${security.captcha.ttl-seconds:300}") long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public CaptchaVO generate() {
        purgeIfNeeded();

        String code = randomCode();
        String id = UUID.randomUUID().toString().replace("-", "");
        store.put(id, new Entry(code, System.currentTimeMillis() + ttlSeconds * 1000L));

        return CaptchaVO.builder()
                .captchaId(id)
                .image("data:image/png;base64," + render(code))
                .expireSeconds((int) ttlSeconds)
                .build();
    }

    @Override
    public void verify(String captchaId, String captchaCode) {
        // 一次性消费：先删除再比对，校验失败也不能重试同一张图
        Entry entry = captchaId == null ? null : store.remove(captchaId);
        if (entry == null || entry.expireAt() < System.currentTimeMillis()) {
            throw new BusinessException(ResultCode.CAPTCHA_ERROR);
        }
        String input = captchaCode == null ? "" : captchaCode.trim();
        if (!entry.code().equalsIgnoreCase(input)) {
            throw new BusinessException(ResultCode.CAPTCHA_ERROR);
        }
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * 绘制验证码图片，返回不带前缀的 Base64（PNG）。
     *
     * <p>刻意画得「有点脏但可读」：字符随机旋转与轻微错位让 OCR 难以切分，
     * 干扰线不穿过字符主体，保证人眼仍能辨认。
     */
    private String render(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 浅色背景，避免与深色字符混在一起
            g.setColor(new Color(245, 247, 250));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            // 干扰线：半透明，覆盖全图形成"干扰带"
            g.setStroke(new BasicStroke(1.2f));
            for (int i = 0; i < NOISE_LINES; i++) {
                g.setColor(randomColor(150, 220));
                g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                        random.nextInt(WIDTH), random.nextInt(HEIGHT));
            }

            // 噪点
            for (int i = 0; i < NOISE_DOTS; i++) {
                image.setRGB(random.nextInt(WIDTH), random.nextInt(HEIGHT), randomColor(120, 200).getRGB());
            }

            // 字符：字号 26、加粗，逐字符随机旋转
            Font font = new Font(Font.SANS_SERIF, Font.BOLD, 26);
            int step = WIDTH / (CODE_LENGTH + 1);
            for (int i = 0; i < code.length(); i++) {
                AffineTransform saved = g.getTransform();
                int x = step * (i + 1) - 8;
                int y = HEIGHT / 2 + 9;
                double angle = (random.nextDouble() - 0.5) * Math.toRadians(50);
                g.rotate(angle, x, y);
                g.setFont(font);
                g.setColor(randomColor(30, 110));
                g.drawString(String.valueOf(code.charAt(i)), x, y);
                g.setTransform(saved);
            }
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            // 绘图只在内存中发生，写失败说明 JDK 图像编码异常，属于环境问题
            log.error("验证码图片生成失败", e);
            throw new BusinessException(ResultCode.PARAM_ERROR, "验证码生成失败，请稍后重试");
        }
    }

    private Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(min + random.nextInt(range), min + random.nextInt(range), min + random.nextInt(range));
    }

    /**
     * 容量保护：仅在超上限时触发，正常流量下没有额外开销。
     */
    private void purgeIfNeeded() {
        if (store.size() < MAX_ENTRIES) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Entry>> it = store.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().expireAt() < now) {
                it.remove();
            }
        }
        if (store.size() >= MAX_ENTRIES) {
            store.clear();
            log.warn("验证码缓存条目过多，已整体清空（上限 {}）", MAX_ENTRIES);
        }
    }

    /** 单条验证码记录：答案 + 过期时间戳 */
    private record Entry(String code, long expireAt) {
    }
}
