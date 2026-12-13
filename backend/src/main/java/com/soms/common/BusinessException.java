package com.soms.common;

import lombok.Getter;

/**
 * 业务异常：携带业务码，由 GlobalExceptionHandler 统一转 Result
 *
 * <p>Service 层业务规则/状态机守卫失败时抛出（如 409 状态冲突、404 资源不存在）。</p>
 *
 * @author dev-1
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 业务码（见 ResultCode） */
    private final int code;

    /** 按枚举默认提示抛出 */
    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.code = resultCode.getCode();
    }

    /** 按枚举码 + 自定义提示抛出 */
    public BusinessException(ResultCode resultCode, String msg) {
        super(msg);
        this.code = resultCode.getCode();
    }

    /** 按自定义码 + 提示抛出 */
    public BusinessException(int code, String msg) {
        super(msg);
        this.code = code;
    }
}