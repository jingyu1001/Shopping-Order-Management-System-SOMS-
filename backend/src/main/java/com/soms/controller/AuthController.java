package com.soms.controller;

import com.soms.common.Result;
import com.soms.dto.request.LoginRequest;
import com.soms.dto.request.RegisterRequest;
import com.soms.service.AuthService;
import com.soms.vo.LoginVO;
import com.soms.vo.RegisterVO;
import com.soms.vo.UserProfileVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口（契约 §1）：register/login 白名单，me 需登录
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 注册：成功不发 token（前端跳登录页） */
    @PostMapping("/register")
    public Result<RegisterVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(request));
    }

    /** 登录：返回 token/expiresIn/user（role 字符串） */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    /** 当前登录用户（刷新恢复/校验 token） */
    @GetMapping("/me")
    public Result<UserProfileVO> me() {
        return Result.ok(authService.me());
    }
}