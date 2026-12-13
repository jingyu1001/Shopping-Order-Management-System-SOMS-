// 统计仪表盘接口（阶段四接口契约 v1.0 §2，需 ADMIN）
import http from '../http'

// 经营概览（一次返回）：GET /api/admin/stats/overview
// → data{todayOrderCount,todaySales,totalOrderCount,totalSales,productCount,userCount,statusDistribution[]}
// 口径：todayOrderCount 今日全部状态；todaySales 下单日且 status∈{10,20,30}；totalSales 同口径不限时；
//       productCount 含下架；userCount 仅 role=CUSTOMER；statusDistribution 固定 5 项按码升序零值补齐
//       元素 {status,statusName,count}；金额两位小数，无则 0
export function getOverview() {
  return http.get('/admin/stats/overview')
}