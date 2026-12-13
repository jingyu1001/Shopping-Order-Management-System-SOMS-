package com.soms.vo;

import com.soms.entity.OrderItem;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 订单明细快照元素（契约 §3.3 items）：全快照，不受商品改价/下架影响
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderItemVO {

    /** 明细 id */
    private Long id;

    /** 商品 id（逻辑引用） */
    private Long productId;

    /** 商品名快照 */
    private String productName;

    /** 商品图快照 */
    private String productImage;

    /** 成交单价快照 */
    private BigDecimal unitPrice;

    /** 数量 */
    private Integer quantity;

    /** 小计=单价×数量 */
    private BigDecimal subtotal;

    public static OrderItemVO from(OrderItem item) {
        OrderItemVO vo = new OrderItemVO();
        vo.setId(item.getId());
        vo.setProductId(item.getProductId());
        vo.setProductName(item.getProductName());
        vo.setProductImage(item.getProductImage());
        vo.setUnitPrice(item.getUnitPrice());
        vo.setQuantity(item.getQuantity());
        vo.setSubtotal(item.getSubtotal());
        return vo;
    }
}