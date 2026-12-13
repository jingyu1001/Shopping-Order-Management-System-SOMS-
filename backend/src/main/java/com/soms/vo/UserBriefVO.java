package com.soms.vo;

import com.soms.common.Role;
import com.soms.entity.User;
import lombok.Getter;
import lombok.Setter;

/**
 * 登录响应内嵌用户摘要（契约 §1.2 user 字段）：{userId, username, nickname, role}
 *
 * <p>role 出口映射为字符串 CUSTOMER/ADMIN；绝不携带密码哈希。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class UserBriefVO {

    /** 用户 id */
    private Long userId;

    /** 登录名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 角色字符串 CUSTOMER/ADMIN */
    private String role;

    public static UserBriefVO from(User user) {
        UserBriefVO vo = new UserBriefVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(Role.nameOf(user.getRole()));
        return vo;
    }
}