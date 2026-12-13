package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 收货地址实体（表 address；每人至多一个默认，应用层事务保证）
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("address")
public class Address {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属用户 */
    private Long userId;

    /** 收货人 */
    private String receiverName;

    /** 收货电话 */
    private String receiverPhone;

    /** 省 */
    private String province;

    /** 市 */
    private String city;

    /** 区/县 */
    private String district;

    /** 详细地址 */
    private String detail;

    /** 1默认 0非默认 */
    private Integer isDefault;

    /** 创建时间（DB 默认） */
    private LocalDateTime createdAt;

    /** 更新时间（DB ON UPDATE 自动维护） */
    private LocalDateTime updatedAt;
}