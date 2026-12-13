package com.soms.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 加入购物车请求（契约 §2.2）：quantity 缺省 1，≥1
 *
 * @author dev-1
 */
@Getter
@Setter
public class CartAddRequest {

    /** 商品 id：须存在且上架（Service 校验） */
    @NotNull(message = "商品ID不能为空")
    @Min(value = 1, message = "商品ID须≥1")
    private Long productId;

    /** 数量：缺省 1，≥1；累加后 ≤ 当前库存（Service 校验） */
    @Min(value = 1, message = "数量须≥1")
    private Integer quantity;
}