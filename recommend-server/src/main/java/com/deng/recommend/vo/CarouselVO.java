package com.deng.recommend.vo;

import com.deng.recommend.entity.Carousel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 轮播图视图对象。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CarouselVO {

    private Long id;

    private String title;

    private String subtitle;

    private String imageUrl;

    /** CSS 渐变色值，imageUrl 为空时前端用它做背景 */
    private String bgColor;

    private String linkUrl;

    /** 排序值，越小越靠前（后台列表展示与编辑需要） */
    private Integer sortOrder;

    /**
     * 状态：1 启用 / 0 停用。
     *
     * <p>后台管理列表用它渲染开关，**必须返回**：缺这个字段时前端拿到 null，
     * el-switch 会按 inactive-value 归一成 0 并触发一次 change，
     * 结果就是「一进轮播管理页，所有轮播图被自动关停」。
     */
    private Integer status;

    public static CarouselVO from(Carousel carousel) {
        return CarouselVO.builder()
                .id(carousel.getId())
                .title(carousel.getTitle())
                .subtitle(carousel.getSubtitle())
                .imageUrl(carousel.getImageUrl())
                .bgColor(carousel.getBgColor())
                .linkUrl(carousel.getLinkUrl())
                .sortOrder(carousel.getSortOrder())
                .status(carousel.getStatus())
                .build();
    }
}
