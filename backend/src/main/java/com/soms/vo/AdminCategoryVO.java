package com.soms.vo;

import com.soms.entity.Category;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 后台分类列表响应（契约 §3.1）：公开字段 + productCount（含下架）+ createdAt
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminCategoryVO {

    /** 分类 id */
    private Long id;

    /** 分类名 */
    private String name;

    /** 排序值 */
    private Integer sortOrder;

    /** 该分类下商品数（含下架，供删除前置提示） */
    private Long productCount;

    /** 创建时间 */
    private LocalDateTime createdAt;

    public static AdminCategoryVO from(Category category, long productCount) {
        AdminCategoryVO vo = new AdminCategoryVO();
        vo.setId(category.getId());
        vo.setName(category.getName());
        vo.setSortOrder(category.getSortOrder());
        vo.setProductCount(productCount);
        vo.setCreatedAt(category.getCreatedAt());
        return vo;
    }
}