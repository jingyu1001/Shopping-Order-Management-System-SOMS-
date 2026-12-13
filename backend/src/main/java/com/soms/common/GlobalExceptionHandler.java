package com.soms.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 全局异常处理（架构 §9 + 阶段二契约 §0）
 *
 * <p>统一转 Result，HTTP 状态码保持 200（业务错误走 code）：
 * BusinessException → 其自身 code；参数校验（BindException，含 MethodArgumentNotValidException）
 * → 400 + 首条字段错误；路径参数类型不匹配 → 400；请求体不可读 → 400；
 * 其余异常 → 500，日志记栈、响应不泄露内部细节。</p>
 *
 * <p>500 文案按契约分路径：/api/auth/** 与 /api/products/**（公开商品）契约定稿
 * 「服务器繁忙，请稍后重试」（契约 §1.1/§1.2/§2.3）；其余路径（含阶段一 /api/db-check
 * 与后台管理接口）维持「服务器内部错误」，保证阶段一已验收行为不变。</p>
 *
 * @author dev-1
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 契约 §1/§2.3 定稿的 500 文案（认证与公开商品路径） */
    private static final String MSG_BUSY = "服务器繁忙，请稍后重试";

    /** 业务异常：按异常携带的业务码返回 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常：code={}，msg={}", e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验异常：400 + 首条错误。
     * 说明：Spring 6 中 MethodArgumentNotValidException 继承 BindException，一个处理器即可覆盖
     * （@RequestBody 校验与 @ModelAttribute query 绑定校验）。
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

    /** 路径/查询参数类型不匹配（如 /api/admin/products/abc）→ 400 通用提示；
     *  公开商品详情的「商品ID非法」由 ProductController 局部处理器优先覆盖 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配：{}", e.getName());
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), "参数类型不正确");
    }

    /** 请求体不可读（JSON 语法错误/缺失）→ 400 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("请求体不可读：{}", e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), "请求体格式不正确");
    }

    /** 兜底异常：500，日志记录完整堆栈，响应只给通用提示（不泄内部细节）；文案按契约分路径 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("未处理异常", e);
        String path = request.getRequestURI();
        boolean busyPath = path != null && (path.startsWith("/api/auth/") || path.startsWith("/api/products"));
        return Result.fail(ResultCode.INTERNAL_ERROR.getCode(),
                busyPath ? MSG_BUSY : ResultCode.INTERNAL_ERROR.getMsg());
    }
}