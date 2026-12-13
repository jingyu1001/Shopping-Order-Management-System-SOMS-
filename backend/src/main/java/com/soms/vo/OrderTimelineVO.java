package com.soms.vo;

import com.soms.entity.Order;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 订单状态时间线（契约 §3.3 timeline）：未发生的时间为 null
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderTimelineVO {

    /** 下单时间 */
    private LocalDateTime createdAt;

    /** 支付时间（可 null） */
    private LocalDateTime payTime;

    /** 发货时间（可 null） */
    private LocalDateTime shipTime;

    /** 完成时间（可 null） */
    private LocalDateTime finishTime;

    /** 取消时间（可 null） */
    private LocalDateTime cancelTime;

    public static OrderTimelineVO from(Order order) {
        OrderTimelineVO vo = new OrderTimelineVO();
        vo.setCreatedAt(order.getCreatedAt());
        vo.setPayTime(order.getPayTime());
        vo.setShipTime(order.getShipTime());
        vo.setFinishTime(order.getFinishTime());
        vo.setCancelTime(order.getCancelTime());
        return vo;
    }
}