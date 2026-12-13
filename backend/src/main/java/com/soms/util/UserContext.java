package com.soms.util;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录用户上下文（ThreadLocal，架构 §7）
 *
 * <p>JwtInterceptor 解析成功后写入，afterCompletion 必须清理（防线程池复用串号）。
 * 资源归属一律以 UserContext.userId 为准，任何接口不接受前端传 userId 定位本人资源。</p>
 *
 * @author dev-1
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    /** 当前登录用户（未登录返回 null） */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 当前登录用户 id（未登录返回 null） */
    public static Long getUserId() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getUserId();
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 请求结束清理（拦截器 afterCompletion 调用） */
    public static void clear() {
        HOLDER.remove();
    }

    /** 登录用户快照（role 为字符串 CUSTOMER/ADMIN） */
    @Getter
    @AllArgsConstructor
    public static class LoginUser {
        /** 用户 id */
        private final Long userId;
        /** 登录名 */
        private final String username;
        /** 角色字符串 */
        private final String role;
    }
}