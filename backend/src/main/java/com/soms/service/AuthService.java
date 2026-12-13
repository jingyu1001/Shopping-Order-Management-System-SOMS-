package com.soms.service;

import com.soms.dto.request.LoginRequest;
import com.soms.dto.request.RegisterRequest;
import com.soms.vo.LoginVO;
import com.soms.vo.RegisterVO;
import com.soms.vo.UserProfileVO;

/**
 * 认证服务（契约 §1：注册/登录/me）
 *
 * @author dev-1
 */
public interface AuthService {

    /** 注册：校验+查重+唯一索引兜底+BCrypt；成功不发 token */
    RegisterVO register(RegisterRequest request);

    /** 登录：防枚举统一文案；禁用账号密码校验通过后 403；返回 token/expiresIn/user */
    LoginVO login(LoginRequest request);

    /** 当前登录用户（userId 取自 JWT） */
    UserProfileVO me();
}