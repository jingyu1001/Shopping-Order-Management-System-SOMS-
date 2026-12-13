package com.soms.controller;

import com.soms.common.Result;
import com.soms.dto.request.PasswordChangeRequest;
import com.soms.dto.request.ProfileUpdateRequest;
import com.soms.service.UserService;
import com.soms.vo.UserProfileVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人中心接口（契约 §5，需登录；userId 取自 JWT，不接受前端传入）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** 查看个人资料（不含密码哈希） */
    @GetMapping("/profile")
    public Result<UserProfileVO> profile() {
        return Result.ok(userService.getProfile());
    }

    /** 部分更新：null=不改；空串清空 phone/email；nickname 空串=不改 */
    @PutMapping("/profile")
    public Result<UserProfileVO> updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return Result.ok(userService.updateProfile(request));
    }

    /** 修改密码：成功后前端清 token 跳登录（旧 token 有效期内仍有效为已声明裁剪） */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(request);
        return Result.ok();
    }
}