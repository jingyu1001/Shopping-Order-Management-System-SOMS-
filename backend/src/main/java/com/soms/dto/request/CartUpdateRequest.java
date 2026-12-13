package com.soms.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 购物车修改数量请求（契约 §2.3）：1~当前库存（含）
 *
 * @author dev-1
 */
@Getter
@Setter
public class CartUpdateRequest {

    /** 数量：≥1，上限为当前库存（Service 校验） */
    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量须≥1")
    private Integer quantity;
}