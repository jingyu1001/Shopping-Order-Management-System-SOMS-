package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 商品分类实体（表 category）
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("category")
public class Category {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 分类名（唯一） */
    private String name;

    /** 排序值，越小越靠前 */
    private Integer sortOrder;

    /** 创建时间（DB 默认） */
    private LocalDateTime createdAt;
}