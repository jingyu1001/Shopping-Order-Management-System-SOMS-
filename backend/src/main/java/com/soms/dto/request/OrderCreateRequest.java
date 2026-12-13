package com.soms.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 下单结算请求（契约 §3.1）
 *
 * <p>cartItemIds 1~50 个，须均为本人购物车条目，去重后处理（Service）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderCreateRequest {

    /** 收货地址 id：须为本人有效地址 */
    @NotNull(message = "收货地址不能为空")
    private Long addressId;

    /** 购物车项 id 列表：1~50 个 */
    @NotEmpty(message = "请至少选择一件商品")
    @Size(max = 50, message = "单次下单商品种类不能超过50")
    private List<Long> cartItemIds;

    /** 买家备注：≤200 字符，可选 */
    @Size(max = 200, message = "备注不能超过200个字符")
    private String remark;
}