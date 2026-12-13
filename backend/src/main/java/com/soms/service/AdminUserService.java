package com.soms.service;

import com.soms.common.PageResult;
import com.soms.dto.query.AdminUserQuery;
import com.soms.vo.AdminUserVO;

/**
 * 后台用户管理服务（契约 §1，FR-17；不提供删除用户）
 *
 * @author dev-1
 */
public interface AdminUserService {

    /** 用户分页：keyword（username OR nickname）/role 字符串/status 筛选，密码哈希绝不出 */
    PageResult<AdminUserVO> pageUsers(AdminUserQuery query);

    /** 禁用/启用：守卫顺序 id 非法→404→管理员目标拒（含自身）→同状态幂等 */
    void changeStatus(Long id, Integer status);
}