package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体（表 orders，避开 SQL 关键字 ORDER）
 *
 * <p>status：0待支付/10已支付/20已发货/30已完成/40已取消；
 * addressSnapshot 为下单时地址 JSON 快照（字符串承载，DB JSON 列），地址删除不影响历史订单。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("orders")
public class Order {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单号（yyyyMMddHHmmss+6位随机数，唯一索引） */
    private String orderNo;

    /** 下单用户 */
    private Long userId;

    /** 状态码（见 OrderStatus） */
    private Integer status;

    /** 订单总额（当前价计算，DECIMAL(10,2)） */
    private BigDecimal totalAmount;

    /** 收货地址 JSON 快照 */
    private String addressSnapshot;

    /** 买家备注（可空） */
    private String remark;

    /** 支付时间（未发生 null） */
    private LocalDateTime payTime;

    /** 发货时间（未发生 null） */
    private LocalDateTime shipTime;

    /** 完成时间（未发生 null） */
    private LocalDateTime finishTime;

    /** 取消时间（未发生 null） */
    private LocalDateTime cancelTime;

    /** 下单时间（DB 默认） */
    private LocalDateTime createdAt;

    /** 更新时间（DB ON UPDATE 自动维护） */
    private LocalDateTime updatedAt;
}