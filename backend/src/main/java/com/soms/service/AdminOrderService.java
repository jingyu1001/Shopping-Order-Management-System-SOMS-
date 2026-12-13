package com.soms.service;

import com.soms.common.PageResult;
import com.soms.dto.query.AdminOrderQuery;
import com.soms.vo.AdminOrderDetailVO;
import com.soms.vo.AdminOrderListVO;

/**
 * 后台订单服务（契约 §4，全部需 ADMIN；发货 CR-02 提前至本阶段）
 *
 * @author dev-1
 */
public interface AdminOrderService {

    /** 全部订单分页：status/orderNo 精确/username 模糊筛选，联查用户名 */
    PageResult<AdminOrderListVO> pageAll(AdminOrderQuery query);

    /** 订单详情（管理视角）：顾客全字段 + userId/username */
    AdminOrderDetailVO getDetail(Long id);

    /** 发货：仅 10→20，记 ship_time（无 user_id 条件） */
    void ship(Long id);
}