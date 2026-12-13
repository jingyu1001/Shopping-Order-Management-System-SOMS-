package com.soms.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 状态分布投影（StatsMapper.selectStatusDistribution）
 *
 * @author 刘月鸣
 */
@Getter
@Setter
public class StatsStatusRow {

    /** 状态码 */
    private Integer status;

    /** 该状态订单数 */
    private Long statusCount;
}