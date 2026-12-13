package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 订单明细实体（表 order_item）
 *
 * <p>阶段二仅用于删除商品时的历史订单引用检查（契约 §4.6）；订单 API 属阶段三。
 * 商品名/图/单价为下单快照，商品改价/删除不影响历史订单。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("order_item")
public class OrderItem {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属订单 */
    private Long orderId;

    /** 商品ID（逻辑引用，无物理外键） */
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
}