package com.soms.vo;

import com.soms.entity.Order;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台订单列表元素（契约 §4.1）：顾客口径 + userId/username（联查）+ payTime/shipTime
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminOrderListVO {

    /** 订单 id */
    private Long id;

    /** 订单号 */
    private String orderNo;

    /** 状态码 */
    private Integer status;

    /** 总额 */
    private BigDecimal totalAmount;

    /** 商品总件数（Σquantity） */
    private Integer itemCount;

    /** 下单时间 */
    private LocalDateTime createdAt;

    /** 下单用户 id */
    private Long userId;

    /** 下单用户登录名（联查） */
    private String username;

    /** 支付时间（可 null） */
    private LocalDateTime payTime;

    /** 发货时间（可 null） */
    private LocalDateTime shipTime;

    public static AdminOrderListVO from(Order order, String username) {
        AdminOrderListVO vo = new AdminOrderListVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setCreatedAt(order.getCreatedAt());
        vo.setUserId(order.getUserId());
        vo.setUsername(username);
        vo.setPayTime(order.getPayTime());
        vo.setShipTime(order.getShipTime());
        return vo;
    }
}