package com.soms.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 后台订单分页查询（契约 §4.1）
 *
 * <p>status 仅合法状态码（Service 校验）；orderNo trim≤32 精确匹配；
 * username trim≤20 模糊匹配（Service 校验与 trim）。</p>
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminOrderQuery {

    /** 状态筛选：仅 0/10/20/30/40 */
    private Integer status;

    /** 订单号：精确匹配，trim ≤32 */
    private String orderNo;

    /** 下单用户登录名：模糊匹配，trim ≤20 */
    private String username;

    /** 页码：默认 1，≥1 */
    @Min(value = 1, message = "页码须≥1")
    private Integer page = 1;

    /** 每页条数：默认 10，1~50 */
    @Min(value = 1, message = "每页条数须在1~50之间")
    @Max(value = 50, message = "每页条数须在1~50之间")
    private Integer size = 10;
}