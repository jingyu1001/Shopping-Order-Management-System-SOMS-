package com.soms.vo;

import com.soms.entity.Order;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 下单响应（契约 §3.1）：{orderId, orderNo, totalAmount, status恒0, createdAt}
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderCreateVO {

    /** 订单 id */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 总额（两位小数） */
    private BigDecimal totalAmount;

    /** 状态（恒 0 待支付） */
    private Integer status;

    /** 下单时间 */
    private LocalDateTime createdAt;

    public static OrderCreateVO from(Order order) {
        OrderCreateVO vo = new OrderCreateVO();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setCreatedAt(order.getCreatedAt());
        return vo;
    }
}