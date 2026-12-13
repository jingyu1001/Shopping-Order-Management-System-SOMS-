package com.soms.vo;

import com.soms.entity.CartItem;
import com.soms.entity.Product;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 购物车列表元素（契约 §2.1：联查商品现价/库存/上架 + valid 可结算标记）
 *
 * <p>valid = productStatus=1 且 stock>0；false 前端标灰。
 * 标灰文案三口径由前端按 productStatus/stock/quantity 判定。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class CartItemVO {

    /** 购物车项 id */
    private Long id;

    /** 商品 id */
    private Long productId;

    /** 商品名（实时） */
    private String productName;

    /** 商品图（实时，可空串） */
    private String productImage;

    /** 当前单价（实时，非加购时价格） */
    private BigDecimal unitPrice;

    /** 数量 */
    private Integer quantity;

    /** 当前库存（实时） */
    private Integer stock;

    /** 1上架 0下架（实时） */
    private Integer productStatus;

    /** 可结算标记 = 上架且库存>0 */
    private Boolean valid;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public static CartItemVO from(CartItem item, Product product) {
        CartItemVO vo = new CartItemVO();
        vo.setId(item.getId());
        vo.setProductId(item.getProductId());
        vo.setQuantity(item.getQuantity());
        vo.setCreatedAt(item.getCreatedAt());
        vo.setUpdatedAt(item.getUpdatedAt());
        if (product == null) {
            // 防御：商品已被物理删除（阶段二删除会同步清理购物车，正常不出现）
            vo.setProductName("商品已失效");
            vo.setProductImage("");
            vo.setUnitPrice(BigDecimal.ZERO);
            vo.setStock(0);
            vo.setProductStatus(0);
            vo.setValid(false);
        } else {
            vo.setProductName(product.getName());
            vo.setProductImage(product.getImageUrl());
            vo.setUnitPrice(product.getPrice());
            vo.setStock(product.getStock());
            vo.setProductStatus(product.getStatus());
            vo.setValid(product.getStatus() != null && product.getStatus() == 1
                    && product.getStock() != null && product.getStock() > 0);
        }
        return vo;
    }
}