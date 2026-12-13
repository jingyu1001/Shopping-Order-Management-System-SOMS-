package com.soms.vo;

import com.soms.entity.Order;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单详情（契约 §3.3）：基本信息 + addressSnapshot + items + timeline
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderDetailVO {

    /** 订单 id */
    private Long id;

    /** 订单号 */
    private String orderNo;

    /** 状态码 */
    private Integer status;

    /** 总额 */
    private BigDecimal totalAmount;

    /** 买家备注（可 null） */
    private String remark;

    /** 下单时地址快照 */
    private AddressSnapshotVO addressSnapshot;

    /** 明细快照列表 */
    private List<OrderItemVO> items;

    /** 状态时间线 */
    private OrderTimelineVO timeline;

    public static OrderDetailVO base(Order order) {
        OrderDetailVO vo = new OrderDetailVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setRemark(order.getRemark());
        vo.setTimeline(OrderTimelineVO.from(order));
        return vo;
    }
}