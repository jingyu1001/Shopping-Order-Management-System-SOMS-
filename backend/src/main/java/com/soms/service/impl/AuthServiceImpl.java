package com.soms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.common.BusinessException;
import com.soms.common.ResultCode;
import com.soms.common.Role;
import com.soms.dto.request.LoginRequest;
import com.soms.dto.request.RegisterRequest;
import com.soms.entity.User;
import com.soms.mapper.UserMapper;
import com.soms.service.AuthService;
import com.soms.util.JwtUtil;
import com.soms.util.UserContext;
import com.soms.vo.LoginVO;
import com.soms.vo.RegisterVO;
import com.soms.vo.UserBriefVO;
import com.soms.vo.UserProfileVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证服务实现（契约 §1，文案逐字落地）
 *
 * @author dev-1
 */
@Service
public class AuthServiceImpl implements AuthService {

    /** 401 定稿文案（契约 §1.3） */
    private static final String MSG_UNAUTHORIZED = "登录已失效，请重新登录";

    /** 登录防枚举统一文案（契约 §1.2：用户不存在或密码错误不区分） */
    private static final String MSG_LOGIN_FAIL = "用户名或密码错误";

    private final UserMapper userMapper;

    private final JwtUtil jwtUtil;

    /** BCrypt 编码器（与 SeedPasswordRunner 同款默认强度） */
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthServiceImpl(UserMapper userMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public RegisterVO register(RegisterRequest request) {
        // 跨字段/语义校验（Bean Validation 之后兜底）
        if (!request.getPassword().equals(request.getPassword().trim())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "密码不能包含首尾空白");
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "两次输入的密码不一致");
        }
        // 查重
        Long count = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, request.getUsername()));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户名已被注册");
        }
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        // 昵称缺省/空串取 username
        String nickname = request.getNickname();
        user.setNickname(nickname == null || nickname.isEmpty() ? request.getUsername() : nickname);
        user.setRole(Role.CUSTOMER.getCode());
        user.setStatus(1);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册唯一索引兜底
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户名已被注册");
        }
        // 注册成功不发 token（前端跳登录页）
        return RegisterVO.of(user.getId(), user.getUsername());
    }

    @Override
    public LoginVO login(LoginRequest request) {
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, request.getUsername()));
        // 防账号枚举：用户不存在与密码错误统一文案
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, MSG_LOGIN_FAIL);
        }
        // 禁用账号：密码校验通过后判断（契约 §1.2）
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        String role = Role.nameOf(user.getRole());
        String token = jwtUtil.sign(user.getId(), user.getUsername(), role);
        return LoginVO.of(token, jwtUtil.getExpireSeconds(), UserBriefVO.from(user));
    }

    @Override
    public UserProfileVO me() {
        User user = currentUser();
        return UserProfileVO.from(user);
    }

    /** 按 JWT 上下文取当前用户；用户已被删除同 401 文案（契约 §1.3） */
    private User currentUser() {
        Long userId = UserContext.getUserId();
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), MSG_UNAUTHORIZED);
        }
        return user;
    }
}