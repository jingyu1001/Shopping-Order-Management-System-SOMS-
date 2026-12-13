package com.soms.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 修改密码请求（契约 §5.3）
 *
 * <p>新旧相同/confirm 一致/首尾空白/旧密码 BCrypt 比对在 Service 兜底。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class PasswordChangeRequest {

    /** 旧密码：6~20位 */
    @NotBlank(message = "旧密码不能为空")
    @Size(min = 6, max = 20, message = "旧密码须为6~20位")
    private String oldPassword;

    /** 新密码：6~20位，不含首尾空白，不得与旧密码相同 */
    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 20, message = "新密码须为6~20位")
    private String newPassword;

    /** 确认密码：与新密码一致 */
    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;
}