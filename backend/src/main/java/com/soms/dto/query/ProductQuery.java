package com.soms.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 公开商品分页查询（契约 §2.2）
 *
 * <p>page 默认 1 ≥1；size 默认 12，1~50；categoryId 可选 ≥1（不存在→空 records）；
 * keyword trim 后 ≤50（Service 校验），空串视为不筛选。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProductQuery {

    /** 页码：默认 1，≥1 */
    @Min(value = 1, message = "页码须≥1")
    private Integer page = 1;

    /** 每页条数：默认 12，1~50 */
    @Min(value = 1, message = "每页条数须在1~50之间")
    @Max(value = 50, message = "每页条数须在1~50之间")
    private Integer size = 12;

    /** 分类筛选：可选，≥1；不存在返回空 records */
    @Min(value = 1, message = "分类ID须≥1")
    private Long categoryId;

    /** 关键词：name 模糊匹配，trim 后 ≤50 */
    private String keyword;
}