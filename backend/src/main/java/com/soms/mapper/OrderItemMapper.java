package com.soms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.soms.entity.OrderItem;

/**
 * 订单明细 Mapper（阶段二仅用于删除商品时的历史订单引用检查）
 *
 * @author dev-1
 */
public interface OrderItemMapper extends BaseMapper<OrderItem> {
}