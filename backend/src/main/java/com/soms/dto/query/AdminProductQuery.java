package com.soms.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 后台商品分页查询（契约 §4.1，含下架）
 *
 * <p>与公开查询差异：size 默认 10；多 status 筛选（仅 0/1，缺省=全部）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminProductQuery {

    /** 页码：默认 1，≥1 */
    @Min(value = 1, message = "页码须≥1")
    private Integer page = 1;

    /** 每页条数：默认 10，1~50 */
    @Min(value = 1, message = "每页条数须在1~50之间")
    @Max(value = 50, message = "每页条数须在1~50之间")
    private Integer size = 10;

    /** 分类筛选：可选，≥1；不存在返回空 records */
    @Min(value = 1, message = "分类ID须≥1")
    private Long categoryId;

    /** 关键词：name 模糊匹配，trim 后 ≤50 */
    private String keyword;

    /** 状态筛选：仅 0/1，缺省=全部 */
    @Min(value = 0, message = "状态值非法")
    @Max(value = 1, message = "状态值非法")
    private Integer status;
}