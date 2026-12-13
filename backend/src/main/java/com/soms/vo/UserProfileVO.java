package com.soms.vo;

import com.soms.common.Role;
import com.soms.entity.User;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 当前用户/个人资料响应（契约 §1.3 me 与 §5.1 profile 同构）
 *
 * <p>{userId, username, nickname, phone, email, role, createdAt}；不含密码哈希。
 * phone/email 可为 null（JSON 显式输出 null）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class UserProfileVO {

    /** 用户 id */
    private Long userId;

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

    /** 注册时间（yyyy-MM-dd HH:mm:ss） */
    private LocalDateTime createdAt;

    public static UserProfileVO from(User user) {
        UserProfileVO vo = new UserProfileVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setRole(Role.nameOf(user.getRole()));
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }
}