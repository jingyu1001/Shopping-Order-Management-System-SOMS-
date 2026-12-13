package com.soms.dto.query;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * 我的订单分页查询（契约 §3.2）：status 仅 0/10/20/30/40（Service 校验），缺省全部
 *
 * @author dev-1
 */
@Getter
@Setter
public class OrderQuery {

    /** 状态筛选：仅合法状态码（Service 校验「状态值非法」） */
    private Integer status;

    /** 页码：默认 1，≥1 */
    @Min(value = 1, message = "页码须≥1")
    private Integer page = 1;

    /** 每页条数：默认 10，1~50 */
    @Min(value = 1, message = "每页条数须在1~50之间")
    @Max(value = 50, message = "每页条数须在1~50之间")
    private Integer size = 10;
}