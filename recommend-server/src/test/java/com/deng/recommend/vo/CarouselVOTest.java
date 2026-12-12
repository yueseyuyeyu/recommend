package com.deng.recommend.vo;

import com.deng.recommend.entity.Carousel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 轮播 VO 的字段映射测试。
 *
 * <p>回归背景：后台轮播列表曾漏返回 {@code status}，前端开关拿到 null 后
 * 按 inactive-value 归一并回写 0，导致「进入轮播管理页，全部轮播被自动关停」。
 * 这里把「VO 必须带状态与排序」固化成断言，防止再次漏字段。
 */
class CarouselVOTest {

    private static Carousel carousel() {
        Carousel c = new Carousel();
        c.setId(1L);
        c.setTitle("新品上架");
        c.setSubtitle("副标题");
        c.setImageUrl("/uploads/carousel/1.png");
        c.setBgColor("linear-gradient(135deg,#ff6a00,#ee0979)");
        c.setLinkUrl("/products");
        c.setSortOrder(3);
        c.setStatus(1);
        return c;
    }

    @Test
    void from_keepsStatusAndSortOrder() {
        CarouselVO vo = CarouselVO.from(carousel());

        assertThat(vo.getStatus()).isEqualTo(1);
        assertThat(vo.getSortOrder()).isEqualTo(3);
        assertThat(vo.getTitle()).isEqualTo("新品上架");
    }

    @Test
    void from_disabledCarousel_keepsZeroStatus() {
        Carousel c = carousel();
        c.setStatus(0);

        assertThat(CarouselVO.from(c).getStatus()).isEqualTo(0);
    }
}
