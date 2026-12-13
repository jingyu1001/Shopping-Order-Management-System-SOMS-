package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 注册响应 data（契约 §1.1）：{userId, username}；注册成功不发 token
 *
 * @author dev-1
 */
@Getter
@Setter
public class RegisterVO {

    /** 新用户 id */
    private Long userId;

    /** 登录名 */
    private String username;

    public static RegisterVO of(Long userId, String username) {
        RegisterVO vo = new RegisterVO();
        vo.setUserId(userId);
        vo.setUsername(username);
        return vo;
    }
}