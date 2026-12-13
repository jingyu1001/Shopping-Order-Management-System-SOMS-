package com.soms.controller.admin;

import com.soms.common.PageResult;
import com.soms.common.Result;
import com.soms.dto.query.AdminOrderQuery;
import com.soms.service.AdminOrderService;
import com.soms.vo.AdminOrderDetailVO;
import com.soms.vo.AdminOrderListVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 后台订单接口（契约 §4，全部需 ADMIN；发货 CR-02 提前至阶段三）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    public AdminOrderController(AdminOrderService adminOrderService) {
        this.adminOrderService = adminOrderService;
    }

    /** 全部订单分页（status/orderNo 精确/username 模糊筛选，联查用户名） */
    @GetMapping
    public Result<PageResult<AdminOrderListVO>> page(@Valid AdminOrderQuery query) {
        return Result.ok(adminOrderService.pageAll(query));
    }

    /** 订单详情（管理视角：顾客全字段 + userId/username） */
    @GetMapping("/{id}")
    public Result<AdminOrderDetailVO> detail(@PathVariable Long id) {
        return Result.ok(adminOrderService.getDetail(id));
    }

    /** 发货（仅 10→20，记 ship_time） */
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id) {
        adminOrderService.ship(id);
        return Result.ok();
    }

    /** 路径参数非数字 → 400「订单ID非法」（契约 v1.1 §0 O-07：订单类接口含 admin，统一文案） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleIdTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(400, "订单ID非法");
    }
}