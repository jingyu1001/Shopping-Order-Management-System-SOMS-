package com.soms.mapper;

import com.soms.dto.StatsCountRow;
import com.soms.dto.StatsStatusRow;
import com.soms.dto.StatsTodayRow;
import com.soms.dto.StatsTotalRow;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 统计聚合 Mapper（契约 §2.1 实现约定：3~4 条聚合 SQL + COALESCE 归 0，禁止全表加载内存统计）
 *
 * <p>销售额口径：status∈{10,20,30} 计入；时间轴=下单日 created_at（不用 pay_time）；
 * 今日口径 created_at >= CURDATE()（服务器本地时区）。</p>
 *
 * @author dev-1
 */
public interface StatsMapper {

    /** 今日：下单数（全部状态）+ 销售额（10/20/30，下单日口径），一条 SQL */
    @Select("SELECT COUNT(*) AS todayOrderCount, "
            + "COALESCE(SUM(CASE WHEN status IN (10, 20, 30) THEN total_amount ELSE 0 END), 0) AS todaySales "
            + "FROM orders WHERE created_at >= CURDATE()")
    StatsTodayRow selectToday();

    /** 累计：订单总数（全部状态）+ 销售额（10/20/30 不限时），一条 SQL */
    @Select("SELECT COUNT(*) AS totalOrderCount, "
            + "COALESCE(SUM(CASE WHEN status IN (10, 20, 30) THEN total_amount ELSE 0 END), 0) AS totalSales "
            + "FROM orders")
    StatsTotalRow selectTotal();

    /** 商品总数（含下架）+ 顾客数（role=0 不含管理员），一条 SQL */
    @Select("SELECT (SELECT COUNT(*) FROM product) AS productCount, "
            + "(SELECT COUNT(*) FROM user WHERE role = 0) AS userCount")
    StatsCountRow selectCounts();

    /** 订单状态分布（GROUP BY，Service 零值补齐 5 项） */
    @Select("SELECT status AS status, COUNT(*) AS statusCount FROM orders GROUP BY status")
    List<StatsStatusRow> selectStatusDistribution();
}