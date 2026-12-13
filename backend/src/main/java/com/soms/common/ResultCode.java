package com.soms.common;

import lombok.Getter;

/**
 * 业务码枚举（架构 §1 约定）
 *
 * <p>200 成功；400 参数/业务校验失败；401 未登录或 token 失效；403 角色/归属越权；
 * 404 资源不存在；409 状态冲突；500 服务器异常。</p>
 *
 * @author dev-1
 */
@Getter
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "成功"),

    /** 参数/业务校验失败 */
    BAD_REQUEST(400, "参数校验失败"),

    /** 未登录或 token 失效 */
    UNAUTHORIZED(401, "未登录或登录已过期"),

    /** 角色/归属越权 */
    FORBIDDEN(403, "无权访问该资源"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 状态冲突（非法状态流转/重复操作） */
    CONFLICT(409, "操作冲突"),

    /** 服务器内部异常 */
    INTERNAL_ERROR(500, "服务器内部错误");

    /** 业务码 */
    private final int code;

    /** 默认中文提示 */
    private final String msg;

    ResultCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}