package com.soms.service.impl;

import com.soms.common.OrderStatus;
import com.soms.dto.StatsCountRow;
import com.soms.dto.StatsStatusRow;
import com.soms.dto.StatsTodayRow;
import com.soms.dto.StatsTotalRow;
import com.soms.mapper.StatsMapper;
import com.soms.service.AdminStatsService;
import com.soms.vo.StatusDistributionVO;
import com.soms.vo.StatsOverviewVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 统计仪表盘实现（契约 §2.1：4 条聚合 SQL 组装，零值补齐，禁止内存全表统计）
 *
 * @author dev-1
 */
@Service
public class AdminStatsServiceImpl implements AdminStatsService {

    private final StatsMapper statsMapper;

    public AdminStatsServiceImpl(StatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    @Override
    public StatsOverviewVO overview() {
        StatsTodayRow today = statsMapper.selectToday();
        StatsTotalRow total = statsMapper.selectTotal();
        StatsCountRow counts = statsMapper.selectCounts();
        Map<Integer, Long> distribution = statsMapper.selectStatusDistribution().stream()
                .collect(Collectors.toMap(StatsStatusRow::getStatus, StatsStatusRow::getStatusCount, (a, b) -> a));

        StatsOverviewVO vo = new StatsOverviewVO();
        vo.setTodayOrderCount(today.getTodayOrderCount() == null ? 0L : today.getTodayOrderCount());
        vo.setTodaySales(scale2(today.getTodaySales()));
        vo.setTotalOrderCount(total.getTotalOrderCount() == null ? 0L : total.getTotalOrderCount());
        vo.setTotalSales(scale2(total.getTotalSales()));
        vo.setProductCount(counts.getProductCount() == null ? 0L : counts.getProductCount());
        vo.setUserCount(counts.getUserCount() == null ? 0L : counts.getUserCount());
        // 固定 5 项按码升序（枚举声明序即码升序），零计数补齐，中文标签
        List<StatusDistributionVO> list = new ArrayList<>();
        for (OrderStatus status : OrderStatus.values()) {
            list.add(StatusDistributionVO.of(status.getCode(), status.getLabel(),
                    distribution.getOrDefault(status.getCode(), 0L)));
        }
        vo.setStatusDistribution(list);
        return vo;
    }

    /** 金额两位小数（COALESCE 归 0 后统一 scale） */
    private BigDecimal scale2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}