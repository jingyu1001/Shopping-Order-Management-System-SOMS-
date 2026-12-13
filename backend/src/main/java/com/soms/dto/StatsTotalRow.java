package com.soms.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 累计统计投影（StatsMapper.selectTotal）
 *
 * @author dev-1
 */
@Getter
@Setter
public class StatsTotalRow {

    /** 累计订单数（全部状态） */
    private Long totalOrderCount;

    /** 累计销售额（status 10/20/30 不限时） */
    private BigDecimal totalSales;
}