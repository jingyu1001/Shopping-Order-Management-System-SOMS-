package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 加购响应（契约 §2.2）：{id, productId, quantity}（合并/新增后的购物车项）
 *
 * @author dev-1
 */
@Getter
@Setter
public class CartAddVO {

    /** 购物车项 id */
    private Long id;

    /** 商品 id */
    private Long productId;

    /** 累加/新增后的数量 */
    private Integer quantity;

    public static CartAddVO of(Long id, Long productId, Integer quantity) {
        CartAddVO vo = new CartAddVO();
        vo.setId(id);
        vo.setProductId(productId);
        vo.setQuantity(quantity);
        return vo;
    }
}