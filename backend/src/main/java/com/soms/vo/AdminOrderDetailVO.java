package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 后台订单详情（契约 §4.2）：顾客详情全字段 + userId + username
 *
 * @author dev-1
 */
@Getter
@Setter
public class AdminOrderDetailVO extends OrderDetailVO {

    /** 下单用户 id */
    private Long userId;

    /** 下单用户登录名 */
    private String username;
}