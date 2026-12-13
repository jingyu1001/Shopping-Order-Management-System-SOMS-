package com.soms.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 今日统计投影（StatsMapper.selectToday）
 *
 * @author dev-1
 */
@Getter
@Setter
public class StatsTodayRow {

    /** 今日下单数（全部状态） */
    private Long todayOrderCount;

    /** 今日销售额（下单日口径，status 10/20/30） */
    private BigDecimal todaySales;
}