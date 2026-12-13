package com.soms.service;

import com.soms.common.PageResult;
import com.soms.dto.query.OrderQuery;
import com.soms.dto.request.OrderCreateRequest;
import com.soms.vo.OrderCreateVO;
import com.soms.vo.OrderDetailVO;
import com.soms.vo.OrderListVO;

/**
 * 订单服务（契约 §3：七步事务下单/状态守卫/取消回补库存）
 *
 * @author dev-1
 */
public interface OrderService {

    /** 下单结算：七步事务，任一步失败整体回滚 */
    OrderCreateVO create(OrderCreateRequest request);

    /** 我的订单分页：status 筛选，createdAt/id 降序，含件数/种类/首件快照 */
    PageResult<OrderListVO> pageMine(OrderQuery query);

    /** 订单详情：addressSnapshot/items/timeline，归属 404 */
    OrderDetailVO getDetail(Long id);

    /** 模拟支付：仅 0→10，记 pay_time */
    void pay(Long id);

    /** 取消：仅 0→40，记 cancel_time，事务回补库存 */
    void cancel(Long id);

    /** 确认收货：仅 20→30，记 finish_time */
    void confirm(Long id);
}