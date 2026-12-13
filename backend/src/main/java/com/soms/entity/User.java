package com.soms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 用户实体（表 user；role：0顾客/1管理员，status：1正常/0禁用）
 *
 * <p>passwordHash 绝不出 Controller（对外一律 VO）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
@TableName("user")
public class User {

    /** 主键（自增） */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录名（4~20位字母数字下划线，唯一） */
    private String username;

    /** BCrypt 哈希（60字符） */
    private String passwordHash;

    /** 昵称 */
    private String nickname;

    /** 手机号（可空） */
    private String phone;

    /** 邮箱（可空） */
    private String email;

    /** 角色：0顾客 1管理员（出口映射为 CUSTOMER/ADMIN） */
    private Integer role;

    /** 状态：1正常 0禁用 */
    private Integer status;

    /** 创建时间（DB 默认 CURRENT_TIMESTAMP） */
    private LocalDateTime createdAt;

    /** 更新时间（DB ON UPDATE 自动维护） */
    private LocalDateTime updatedAt;
}