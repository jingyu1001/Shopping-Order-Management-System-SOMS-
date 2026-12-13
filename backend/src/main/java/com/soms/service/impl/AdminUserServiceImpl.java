package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.soms.common.BusinessException;
import com.soms.common.PageResult;
import com.soms.common.ResultCode;
import com.soms.common.Role;
import com.soms.dto.query.AdminUserQuery;
import com.soms.entity.User;
import com.soms.mapper.UserMapper;
import com.soms.service.AdminUserService;
import com.soms.vo.AdminUserVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 后台用户管理实现（契约 §1：筛选/role 字符串映射/守卫顺序/幂等；不实现 DELETE）
 *
 * @author dev-1
 */
@Service
public class AdminUserServiceImpl implements AdminUserService {

    private final UserMapper userMapper;

    public AdminUserServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public PageResult<AdminUserVO> pageUsers(AdminUserQuery query) {
        // keyword：trim ≤20，CR-07 通配符转义，username OR nickname 模糊
        String keyword = normalizeKeyword(query.getKeyword());
        // role：字符串口径校验后映射 DB 0/1
        Integer roleCode = null;
        if (query.getRole() != null && !query.getRole().isEmpty()) {
            if (Role.CUSTOMER.name().equals(query.getRole())) {
                roleCode = Role.CUSTOMER.getCode();
            } else if (Role.ADMIN.name().equals(query.getRole())) {
                roleCode = Role.ADMIN.getCode();
            } else {
                throw new BusinessException(ResultCode.BAD_REQUEST, "角色值非法");
            }
        }
        // status：仅 0/1
        if (query.getStatus() != null && query.getStatus() != 0 && query.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态值非法");
        }
        LambdaQueryWrapper<User> wrapper = Wrappers.<User>lambdaQuery()
                .eq(roleCode != null, User::getRole, roleCode)
                .eq(query.getStatus() != null, User::getStatus, query.getStatus())
                .and(keyword != null, w -> w.like(User::getUsername, keyword).or().like(User::getNickname, keyword))
                .orderByDesc(User::getCreatedAt)
                .orderByDesc(User::getId);
        Page<User> page = userMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        List<AdminUserVO> records = page.getRecords().stream().map(AdminUserVO::from).collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public void changeStatus(Long id, Integer status) {
        // 守卫 1：id 非法（非数字由控制器局部处理器拦截，≤0 在此）
        if (id == null || id < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户ID非法");
        }
        // 守卫 2：用户不存在
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "用户不存在");
        }
        // 守卫 3：目标为管理员（含操作者自身与其他管理员），禁用/启用均拒（防锁死，管理员状态恒 1）
        if (user.getRole() != null && user.getRole() == Role.ADMIN.getCode()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "管理员账号不可禁用");
        }
        // 守卫 4：同状态幂等直接返回
        if (user.getStatus() != null && user.getStatus().equals(status)) {
            return;
        }
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, id)
                .set(User::getStatus, status));
    }

    /** keyword trim ≤20 + CR-07 通配符转义（与商品搜索同口径）；空串不筛选 */
    private String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > 20) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "搜索关键词不能超过20个字符");
        }
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}