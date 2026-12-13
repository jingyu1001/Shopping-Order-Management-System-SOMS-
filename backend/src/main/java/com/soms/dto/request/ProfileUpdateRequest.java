package com.soms.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 个人资料部分更新请求（契约 §5.2）
 *
 * <p>三字段均可选：null/未提交=不修改；空串=清空 phone/email；nickname 空串视为不修改。
 * nickname 长度（提交且非空时 1~30）在 Service 校验；username/role/status 不接受前端修改。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProfileUpdateRequest {

    /** 昵称：提交且非空时 1~30 字符；空串=不修改 */
    private String nickname;

    /** 手机号：空串允许（清空）；非空须 ^1[3-9]\d{9}$ */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 邮箱：空串允许（清空）；非空须标准邮箱格式且 ≤50 字符 */
    @Pattern(regexp = "^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱不能超过50个字符")
    private String email;
}