package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 购物车项实体（表 cart_item）
 *
 * <p>阶段二仅用于删除商品时同步清理引用（契约 §4.6）；购物车 API 属阶段三。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("cart_item")
public class CartItem {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属用户 */
    private Long userId;

    /** 商品 */
    private Long productId;

    /** 数量 */
    private Integer quantity;

    /** 创建时间（DB 默认） */
    private LocalDateTime createdAt;

    /** 更新时间（DB ON UPDATE 自动维护） */
    private LocalDateTime updatedAt;
}