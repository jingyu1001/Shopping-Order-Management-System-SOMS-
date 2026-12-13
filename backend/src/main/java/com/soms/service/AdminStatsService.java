package com.soms.service;

import com.soms.vo.StatsOverviewVO;

/**
 * 统计仪表盘服务（契约 §2，FR-18：聚合 SQL，禁止内存全表统计）
 *
 * @author dev-1
 */
public interface AdminStatsService {

    /** 经营概览：7 字段一次返回，状态分布 5 项零值补齐 */
    StatsOverviewVO overview();
}