package com.soms.vo;

import com.soms.entity.Product;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台商品列表元素（契约 §4.1 records）：公开列表字段 + status + updatedAt（含下架）
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminProductListVO {

    /** 商品 id */
    private Long id;

    /** 商品名 */
    private String name;

    /** 单价（两位小数） */
    private BigDecimal price;

    /** 库存 */
    private Integer stock;

    /** 主图 URL */
    private String imageUrl;

    /** 所属分类 id */
    private Long categoryId;

    /** 分类名（联查） */
    private String categoryName;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 状态：0下架 1上架 */
    private Integer status;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public static AdminProductListVO from(Product product, String categoryName) {
        AdminProductListVO vo = new AdminProductListVO();
        vo.setId(product.getId());
        vo.setName(product.getName());
        vo.setPrice(product.getPrice());
        vo.setStock(product.getStock());
        vo.setImageUrl(product.getImageUrl());
        vo.setCategoryId(product.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setCreatedAt(product.getCreatedAt());
        vo.setStatus(product.getStatus());
        vo.setUpdatedAt(product.getUpdatedAt());
        return vo;
    }
}