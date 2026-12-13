package com.soms.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 后台用户分页查询（契约 §1.1）
 *
 * <p>keyword trim≤20（username OR nickname 模糊，CR-07 转义）；
 * role 字符串 CUSTOMER/ADMIN（Service 校验映射 DB 0/1）；status 仅 0/1（Service 校验）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminUserQuery {

    /** 页码：默认 1，≥1 */
    @Min(value = 1, message = "页码须≥1")
    private Integer page = 1;

    /** 每页条数：默认 10，1~50 */
    @Min(value = 1, message = "每页条数须在1~50之间")
    @Max(value = 50, message = "每页条数须在1~50之间")
    private Integer size = 10;

    /** 关键词：username 或 nickname 模糊，trim ≤20 */
    private String keyword;

    /** 角色筛选：仅 CUSTOMER/ADMIN 字符串 */
    private String role;

    /** 状态筛选：仅 0/1 */
    private Integer status;
}