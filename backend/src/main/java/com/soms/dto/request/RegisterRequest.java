package com.soms.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 注册请求（契约 §1.1）
 *
 * <p>confirmPassword 一致性、password 首尾空白为跨字段/语义校验，在 Service 兜底。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class RegisterRequest {

    /** 登录名：4~20位字母数字下划线，全局唯一 */
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_]{4,20}$", message = "用户名须为4~20位字母、数字或下划线")
    private String username;

    /** 密码：6~20位，不含首尾空白（Service 校验） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码须为6~20位")
    private String password;

    /** 确认密码：必须与 password 一致（Service 校验） */
    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;

    /** 昵称：≤30字符；缺省/空串取 username */
    @Size(max = 30, message = "昵称不能超过30个字符")
    private String nickname;
}