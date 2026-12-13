package com.soms.common;

import lombok.Getter;

/**
 * 订单状态枚举（架构 §6.3 / 阶段三契约 §5 状态机）
 *
 * <p>迁移仅 0→10（支付）、0→40（取消，回补库存）、10→20（发货）、20→30（收货）；
 * 终态 30/40 无出边；已支付后不可取消/退款；无超时自动取消。</p>
 *
 * @author dev-1
 */
@Getter
public enum OrderStatus {

    /** 待支付 */
    PENDING_PAYMENT(0),

    /** 已支付 */
    PAID(10),

    /** 已发货 */
    SHIPPED(20),

    /** 已完成（终态） */
    COMPLETED(30),

    /** 已取消（终态） */
    CANCELLED(40);

    /** DB 状态码 */
    private final int code;

    OrderStatus(int code) {
        this.code = code;
    }

    /** 状态码合法性（列表筛选参数校验用） */
    public static boolean isValidCode(Integer code) {
        if (code == null) {
            return false;
        }
        for (OrderStatus s : values()) {
            if (s.code == code) {
                return true;
            }
        }
        return false;
    }
}