package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 购物车改数量响应（契约 §2.3）：{id, quantity}
 *
 * @author dev-1
 */
@Getter
@Setter
public class CartUpdateVO {

    /** 购物车项 id */
    private Long id;

    /** 修改后数量 */
    private Integer quantity;

    public static CartUpdateVO of(Long id, Integer quantity) {
        CartUpdateVO vo = new CartUpdateVO();
        vo.setId(id);
        vo.setQuantity(quantity);
        return vo;
    }
}