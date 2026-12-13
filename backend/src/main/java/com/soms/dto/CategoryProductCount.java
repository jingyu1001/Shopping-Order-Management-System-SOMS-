package com.soms.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 分类商品数投影（ProductMapper.countGroupByCategory 专用，非对外 DTO）
 *
 * @author dev-1
 */
@Getter
@Setter
public class CategoryProductCount {

    /** 分类 id */
    private Long categoryId;

    /** 该分类下商品数（含下架） */
    private Long productCount;
}