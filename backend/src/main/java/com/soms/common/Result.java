package com.soms.common;

import lombok.Data;

/**
 * 统一响应体（架构 §1：{code, msg, data}）
 *
 * <p>HTTP 状态码统一 200，业务成败由 code 表达；前端 axios 拦截器按 code 分流。</p>
 *
 * @param <T> data 载荷类型
 * @author dev-1
 */
@Data
public class Result<T> {

    /** 业务码：200 成功；400/401/403/404/409/500 见 ResultCode */
    private int code;

    /** 提示信息（成功为「成功」，失败为可展示给用户的中文说明） */
    private String msg;

    /** 数据载荷 */
    private T data;

    /** 成功（带数据） */
    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.setCode(ResultCode.SUCCESS.getCode());
        r.setMsg(ResultCode.SUCCESS.getMsg());
        r.setData(data);
        return r;
    }

    /** 成功（无数据） */
    public static <T> Result<T> ok() {
        return ok(null);
    }

    /** 失败（自定义码与提示） */
    public static <T> Result<T> fail(int code, String msg) {
        Result<T> r = new Result<>();
        r.setCode(code);
        r.setMsg(msg);
        return r;
    }

    /** 失败（按枚举） */
    public static <T> Result<T> fail(ResultCode resultCode) {
        return fail(resultCode.getCode(), resultCode.getMsg());
    }
}