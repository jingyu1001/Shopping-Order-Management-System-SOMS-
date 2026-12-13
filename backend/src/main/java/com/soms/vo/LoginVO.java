package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 登录响应 data（契约 §1.2）：{token, expiresIn, user}
 *
 * @author dev-1
 */
@Getter
@Setter
public class LoginVO {

    /** JWT（前端存 localStorage） */
    private String token;

    /** 有效期秒数（86400） */
    private Long expiresIn;

    /** 用户摘要 */
    private UserBriefVO user;

    public static LoginVO of(String token, long expiresIn, UserBriefVO user) {
        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(expiresIn);
        vo.setUser(user);
        return vo;
    }
}