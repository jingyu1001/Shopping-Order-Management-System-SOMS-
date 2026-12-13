package com.soms.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 登录请求（契约 §1.2）
 *
 * @author dev-1
 */
@Getter
@Setter
public class LoginRequest {

    /** 登录名：同注册正则 */
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_]{4,20}$", message = "用户名须为4~20位字母、数字或下划线")
    private String username;

    /** 密码：6~20位 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码须为6~20位")
    private String password;
}