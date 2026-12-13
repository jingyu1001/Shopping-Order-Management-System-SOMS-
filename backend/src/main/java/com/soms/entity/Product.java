package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体（表 product；status：1上架/0下架）
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("product")
public class Product {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属分类 */
    private Long categoryId;

    /** 商品名 */
    private String name;

    /** 商品描述（可空） */
    private String description;

    /** 单价（元，DECIMAL(10,2)） */
    private BigDecimal price;

    /** 库存 */
    private Integer stock;

    /** 主图 URL（可空串，前端占位图） */
    private String imageUrl;

    /** 状态：1上架 0下架 */
    private Integer status;

    /** 创建时间（DB 默认） */
    private LocalDateTime createdAt;

    /** 更新时间（DB ON UPDATE 自动维护） */
    private LocalDateTime updatedAt;
}