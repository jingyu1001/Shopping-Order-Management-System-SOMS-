package com.soms.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.soms.common.Result;
import com.soms.common.Role;
import com.soms.util.JwtUtil;
import com.soms.util.UserContext;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * JWT 认证拦截器（契约 §0，架构 §7）
 *
 * <p>白名单（无需 token）：POST /api/auth/register、POST /api/auth/login、
 * GET /api/products/**、GET /api/categories、GET /api/health、GET /api/db-check。
 * 其余一律需登录；/api/admin/** 额外要求 role=ADMIN。</p>
 *
 * <p>解析失败/过期/伪造 → 401「登录已失效，请重新登录」；角色不足 → 403「无管理员权限」。
 * HTTP 状态码恒 200，业务码走响应体。解析成功写入 UserContext，afterCompletion 清理。</p>
 *
 * @author dev-1
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(JwtInterceptor.class);

    /** 401 定稿文案（契约 §1.3） */
    private static final String MSG_UNAUTHORIZED = "登录已失效，请重新登录";

    /** 403 定稿文案（契约 §3） */
    private static final String MSG_FORBIDDEN = "无管理员权限";

    private static final String BEARER_PREFIX = "Bearer ";

    private final AntPathMatcher matcher = new AntPathMatcher();

    private final JwtUtil jwtUtil;

    private final ObjectMapper objectMapper;

    public JwtInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // CORS 预检放行（正式请求仍会走完整校验）
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        String method = request.getMethod();
        if (isWhitelisted(path, method)) {
            return true;
        }
        // 解析 Authorization: Bearer <token>
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return writeError(response, 401, MSG_UNAUTHORIZED);
        }
        Claims claims;
        try {
            claims = jwtUtil.parse(header.substring(BEARER_PREFIX.length()).trim());
        } catch (Exception e) {
            // 过期/伪造/格式非法统一 401，不区分原因（防探测）
            log.debug("token 解析失败：{}", e.getMessage());
            return writeError(response, 401, MSG_UNAUTHORIZED);
        }
        String role = claims.get("role", String.class);
        // /api/admin/** 额外要求 ADMIN
        if (matcher.match("/api/admin/**", path) && !Role.isAdmin(role)) {
            return writeError(response, 403, MSG_FORBIDDEN);
        }
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            return writeError(response, 401, MSG_UNAUTHORIZED);
        }
        UserContext.set(new UserContext.LoginUser(userId, claims.get("username", String.class), role));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 防线程池复用串号，必须清理
        UserContext.clear();
    }

    /** 白名单判定（路径 + 方法双重匹配，契约 §0） */
    private boolean isWhitelisted(String path, String method) {
        if (HttpMethod.GET.matches(method)) {
            return matcher.match("/api/products", path)
                    || matcher.match("/api/products/**", path)
                    || matcher.match("/api/categories", path)
                    || matcher.match("/api/health", path)
                    || matcher.match("/api/db-check", path);
        }
        if (HttpMethod.POST.matches(method)) {
            return matcher.match("/api/auth/register", path)
                    || matcher.match("/api/auth/login", path);
        }
        return false;
    }

    /** 直接写 JSON 错误响应（HTTP 恒 200，业务码走 code），中断请求 */
    private boolean writeError(HttpServletResponse response, int code, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, msg)));
        return false;
    }
}