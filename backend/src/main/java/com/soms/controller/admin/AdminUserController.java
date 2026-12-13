package com.soms.controller.admin;

import com.soms.common.PageResult;
import com.soms.common.Result;
import com.soms.dto.query.AdminUserQuery;
import com.soms.dto.request.UserStatusRequest;
import com.soms.service.AdminUserService;
import com.soms.vo.AdminUserVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 后台用户管理接口（契约 §1，需 ADMIN；**不提供 DELETE**——订单外键保护，契约明示不实现）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    /** 用户分页列表（keyword/role 字符串/status 筛选，密码哈希绝不出） */
    @GetMapping
    public Result<PageResult<AdminUserVO>> page(@Valid AdminUserQuery query) {
        return Result.ok(adminUserService.pageUsers(query));
    }

    /** 禁用/启用（守卫顺序：id 非法→404→管理员目标拒→同状态幂等） */
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        adminUserService.changeStatus(id, request.getStatus());
        return Result.ok();
    }

    /** 路径参数非数字 → 400「用户ID非法」（契约 §1.2 守卫 1） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleIdTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(400, "用户ID非法");
    }
}