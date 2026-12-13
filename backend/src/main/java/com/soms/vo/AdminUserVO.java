package com.soms.vo;

import com.soms.common.Role;
import com.soms.entity.User;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 后台用户列表元素（契约 §1.1）：role 字符串口径，**绝不携带 passwordHash**
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminUserVO {

    /** 用户 id */
    private Long id;

    /** 登录名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 手机号（可 null） */
    private String phone;

    /** 邮箱（可 null） */
    private String email;

    /** 角色字符串 CUSTOMER/ADMIN */
    private String role;

    /** 1正常 0禁用 */
    private Integer status;

    /** 注册时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public static AdminUserVO from(User user) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setRole(Role.nameOf(user.getRole()));
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        vo.setUpdatedAt(user.getUpdatedAt());
        return vo;
    }
}