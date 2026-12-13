package com.soms.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理（架构 §9）
 *
 * <p>统一转 Result，HTTP 状态码保持 200（业务错误走 code）：
 * BusinessException → 其自身 code；参数校验（BindException，含 MethodArgumentNotValidException）
 * → 400 + 首条字段错误；其余异常 → 500，日志记栈、响应不泄露内部细节。</p>
 *
 * @author dev-1
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：按异常携带的业务码返回 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常：code={}，msg={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验异常：400 + 首条错误。
     * 说明：Spring 6 中 MethodArgumentNotValidException 继承 BindException，一个处理器即可覆盖。
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse(ResultCode.BAD_REQUEST.getMsg());
        log.warn("参数校验失败：{}", msg);
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), msg);
    }

    /** 兜底异常：500，日志记录完整堆栈，响应只给通用提示（不泄内部细节） */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("未处理异常", e);
        return Result.fail(ResultCode.INTERNAL_ERROR);
    }
}