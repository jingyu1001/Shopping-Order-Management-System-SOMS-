package com.soms.vo;

import com.soms.entity.Product;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 商品详情响应（契约 §2.3 公开详情 与 §4.2 后台编辑回显 同构）
 *
 * <p>列表字段 + description + status + updatedAt。
 * 公开详情 status 恒 1（能查到即上架）；后台回显可查下架（status 0/1）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProductDetailVO {

    /** 商品 id */
    private Long id;

    /** 商品名 */
    private String name;

    /** 单价（两位小数） */
    private java.math.BigDecimal price;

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

    /** 商品描述（可 null） */
    private String description;

    /** 状态：0下架 1上架 */
    private Integer status;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public static ProductDetailVO from(Product product, String categoryName) {
        ProductDetailVO vo = new ProductDetailVO();
        vo.setId(product.getId());
        vo.setName(product.getName());
        vo.setPrice(product.getPrice());
        vo.setStock(product.getStock());
        vo.setImageUrl(product.getImageUrl());
        vo.setCategoryId(product.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setCreatedAt(product.getCreatedAt());
        vo.setDescription(product.getDescription());
        vo.setStatus(product.getStatus());
        vo.setUpdatedAt(product.getUpdatedAt());
        return vo;
    }
}