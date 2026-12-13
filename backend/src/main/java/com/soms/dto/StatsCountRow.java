package com.soms.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 商品/用户计数投影（StatsMapper.selectCounts）
 *
 * @author dev-1
 */
@Getter
@Setter
public class StatsCountRow {

    /** 商品总数（含下架） */
    private Long productCount;

    /** 顾客数（role=CUSTOMER，不含管理员） */
    private Long userCount;
}