package com.soms.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 用户禁用/启用请求（契约 §1.2）：status 仅 0/1，非法统一「状态值非法」
 *
 * @author dev-1
 */
@Getter
@Setter
public class UserStatusRequest {

    /** 目标状态：0禁用 1启用 */
    @NotNull(message = "状态值非法")
    @Min(value = 0, message = "状态值非法")
    @Max(value = 1, message = "状态值非法")
    private Integer status;
}