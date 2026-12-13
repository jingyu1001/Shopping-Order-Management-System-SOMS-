package com.soms.controller;

import com.soms.common.PageResult;
import com.soms.common.Result;
import com.soms.dto.query.OrderQuery;
import com.soms.dto.request.OrderCreateRequest;
import com.soms.service.OrderService;
import com.soms.vo.OrderCreateVO;
import com.soms.vo.OrderDetailVO;
import com.soms.vo.OrderListVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 订单接口（契约 §3，需登录；七步事务下单/状态守卫/归属 404）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** 下单结算（七步事务，任一步失败整体回滚） */
    @PostMapping
    public Result<OrderCreateVO> create(@Valid @RequestBody OrderCreateRequest request) {
        return Result.ok(orderService.create(request));
    }

    /** 我的订单分页（status 筛选，含件数/种类/首件快照） */
    @GetMapping
    public Result<PageResult<OrderListVO>> page(@Valid OrderQuery query) {
        return Result.ok(orderService.pageMine(query));
    }

    /** 订单详情（addressSnapshot/items/timeline） */
    @GetMapping("/{id}")
    public Result<OrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(orderService.getDetail(id));
    }

    /** 模拟支付（仅 0→10） */
    @PostMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id) {
        orderService.pay(id);
        return Result.ok();
    }

    /** 取消订单（仅 0→40，事务回补库存） */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok();
    }

    /** 确认收货（仅 20→30） */
    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id) {
        orderService.confirm(id);
        return Result.ok();
    }

    /** 路径参数非数字 → 400「订单ID非法」（与阶段二商品详情同模式；契约 §3.3「400 id 非法」） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleIdTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(400, "订单ID非法");
    }
}