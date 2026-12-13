package com.soms.vo;

import com.soms.entity.Order;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 我的订单列表元素（契约 §3.2）
 *
 * <p>itemCount/itemKinds/首件快照由 Service 批量联查 order_item 装配。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderListVO {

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

    /** 商品种类数 */
    private Integer itemKinds;

    /** 首件商品名快照（卡片展示） */
    private String firstItemName;

    /** 首件商品图快照 */
    private String firstItemImage;

    /** 下单时间 */
    private LocalDateTime createdAt;

    public static OrderListVO from(Order order) {
        OrderListVO vo = new OrderListVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setCreatedAt(order.getCreatedAt());
        return vo;
    }
}