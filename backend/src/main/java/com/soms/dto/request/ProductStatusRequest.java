package com.soms.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 商品上下架请求（契约 §4.5）：status 仅 0/1，非法统一文案「状态值非法」
 *
 * @author dev-1
 */
@Getter
@Setter
public class ProductStatusRequest {

    /** 目标状态：0下架 1上架 */
    @NotNull(message = "状态值非法")
    @Min(value = 0, message = "状态值非法")
    @Max(value = 1, message = "状态值非法")
    private Integer status;
}