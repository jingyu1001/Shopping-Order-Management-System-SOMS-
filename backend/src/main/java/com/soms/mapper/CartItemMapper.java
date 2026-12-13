package com.soms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.soms.entity.CartItem;

/**
 * 购物车项 Mapper（阶段二仅用于删除商品时清理引用）
 *
 * @author dev-1
 */
public interface CartItemMapper extends BaseMapper<CartItem> {
}