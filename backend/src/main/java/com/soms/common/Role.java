package com.soms.common;

import lombok.Getter;

/**
 * 角色枚举（架构 v1.2 §7.1 角色口径）
 *
 * <p>DB 存 TINYINT 0/1；JWT claims 与一切响应中的 role 均为字符串 CUSTOMER/ADMIN，
 * 映射只发生在签发/VO 出口（本枚举），前端 userStore 为唯一归一化点。</p>
 *
 * @author dev-1
 */
@Getter
public enum Role {

    /** 顾客（DB code=0） */
    CUSTOMER(0),

    /** 管理员（DB code=1） */
    ADMIN(1);

    /** DB 存储码 */
    private final int code;

    Role(int code) {
        this.code = code;
    }

    /** DB 码 → 角色字符串（VO 出口/签发统一走这里；非法码按顾客处理，防御性兜底） */
    public static String nameOf(Integer code) {
        return code != null && code == ADMIN.code ? ADMIN.name() : CUSTOMER.name();
    }

    /** 是否管理员 */
    public static boolean isAdmin(String roleName) {
        return ADMIN.name().equals(roleName);
    }
}