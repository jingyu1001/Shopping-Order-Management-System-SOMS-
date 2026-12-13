package com.soms.vo;

import com.soms.entity.Product;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 公开商品列表元素（契约 §2.2 records）
 *
 * <p>{id, name, price, stock, imageUrl, categoryId, categoryName, createdAt}；
 * categoryName 由 Service 联查装配。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProductListVO {

    /** 商品 id */
    private Long id;

    /** 商品名 */
    private String name;

    /** 单价（两位小数） */
    private BigDecimal price;

    /** 库存 */
    private Integer stock;

    /** 主图 URL（可空串，前端占位图） */
    private String imageUrl;

    /** 所属分类 id */
    private Long categoryId;

    /** 分类名（联查） */
    private String categoryName;

    /** 创建时间 */
    private LocalDateTime createdAt;

    public static ProductListVO from(Product product, String categoryName) {
        ProductListVO vo = new ProductListVO();
        vo.setId(product.getId());
        vo.setName(product.getName());
        vo.setPrice(product.getPrice());
        vo.setStock(product.getStock());
        vo.setImageUrl(product.getImageUrl());
        vo.setCategoryId(product.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setCreatedAt(product.getCreatedAt());
        return vo;
    }
}