package com.soms.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/**
 * 经营概览响应（契约 §2.1：7 字段一次返回）
 *
 * @author dev-1
 */
@Getter
@Setter
public class StatsOverviewVO {

    /** 今日下单数（全部状态，created_at >= CURDATE()） */
    private Long todayOrderCount;

    /** 今日销售额（下单日口径，status 10/20/30，两位小数无则 0） */
    private BigDecimal todaySales;

    /** 累计订单数（全部状态） */
    private Long totalOrderCount;

    /** 累计销售额（status 10/20/30 不限时，两位小数无则 0） */
    private BigDecimal totalSales;

    /** 商品总数（含下架） */
    private Long productCount;

    /** 顾客数（role=CUSTOMER，不含管理员） */
    private Long userCount;

    /** 状态分布：固定 5 项按码升序零值补齐 */
    private List<StatusDistributionVO> statusDistribution;
}