package com.soms.controller.admin;

import com.soms.common.Result;
import com.soms.service.AdminStatsService;
import com.soms.vo.StatsOverviewVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统计仪表盘接口（契约 §2，需 ADMIN；7 字段一次返回）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/admin/stats")
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    public AdminStatsController(AdminStatsService adminStatsService) {
        this.adminStatsService = adminStatsService;
    }

    /** 经营概览：今日/累计/商品/顾客/状态分布 */
    @GetMapping("/overview")
    public Result<StatsOverviewVO> overview() {
        return Result.ok(adminStatsService.overview());
    }
}