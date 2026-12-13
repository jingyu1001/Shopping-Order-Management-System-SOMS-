package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.common.BusinessException;
import com.soms.common.ResultCode;
import com.soms.dto.request.PasswordChangeRequest;
import com.soms.dto.request.ProfileUpdateRequest;
import com.soms.entity.User;
import com.soms.mapper.UserMapper;
import com.soms.service.UserService;
import com.soms.util.UserContext;
import com.soms.vo.UserProfileVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 个人中心实现（契约 §5：userId 一律取自 JWT；部分更新语义；改密校验链）
 *
 * @author dev-1
 */
@Service
public class UserServiceImpl implements UserService {

    /** 401 定稿文案 */
    private static final String MSG_UNAUTHORIZED = "登录已失效，请重新登录";

    private final UserMapper userMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserProfileVO getProfile() {
        return UserProfileVO.from(currentUser());
    }

    @Override
    public UserProfileVO updateProfile(ProfileUpdateRequest request) {
        User user = currentUser();
        LambdaUpdateWrapper<User> wrapper = Wrappers.<User>lambdaUpdate().eq(User::getId, user.getId());
        boolean changed = false;
        // nickname：null/空串=不修改；提交且非空时 1~30 字符
        String nickname = request.getNickname();
        if (nickname != null && !nickname.isEmpty()) {
            if (nickname.length() > 30) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "昵称不能超过30个字符");
            }
            wrapper.set(User::getNickname, nickname);
            changed = true;
        }
        // phone：null=不修改；空串=清空（置 NULL）；非空格式已由 Bean Validation 校验
        if (request.getPhone() != null) {
            wrapper.set(User::getPhone, request.getPhone().isEmpty() ? null : request.getPhone());
            changed = true;
        }
        // email：同 phone 语义
        if (request.getEmail() != null) {
            wrapper.set(User::getEmail, request.getEmail().isEmpty() ? null : request.getEmail());
            changed = true;
        }
        if (changed) {
            userMapper.update(null, wrapper);
        }
        return UserProfileVO.from(userMapper.selectById(user.getId()));
    }

    @Override
    public void changePassword(PasswordChangeRequest request) {
        // 请求级校验（格式已由 Bean Validation 兜底）
        if (!request.getNewPassword().equals(request.getNewPassword().trim())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新密码不能包含首尾空白");
        }
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新密码不能与旧密码相同");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "两次输入的密码不一致");
        }
        User user = currentUser();
        // 旧密码 BCrypt 比对
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "旧密码错误");
        }
        // 新密码加密入库（旧 token 24h 内仍有效为已声明裁剪；前端收 200 后清 token 重登）
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, user.getId())
                .set(User::getPasswordHash, passwordEncoder.encode(request.getNewPassword())));
    }

    /** 按 JWT 上下文取当前用户；用户已删除同 401 文案 */
    private User currentUser() {
        Long userId = UserContext.getUserId();
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED.getCode(), MSG_UNAUTHORIZED);
        }
        return user;
    }
}