package com.soms.controller.admin;

import com.soms.common.PageResult;
import com.soms.common.Result;
import com.soms.dto.query.AdminProductQuery;
import com.soms.dto.request.ProductRequest;
import com.soms.dto.request.ProductStatusRequest;
import com.soms.service.AdminProductService;
import com.soms.vo.AdminProductListVO;
import com.soms.vo.ProductDetailVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台商品管理接口（契约 §4，全部需 ADMIN，拦截器统一校验）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final AdminProductService adminProductService;

    public AdminProductController(AdminProductService adminProductService) {
        this.adminProductService = adminProductService;
    }

    /** 分页列表（含下架，status 筛选）；size 默认 10 */
    @GetMapping
    public Result<PageResult<AdminProductListVO>> page(@Valid AdminProductQuery query) {
        return Result.ok(adminProductService.pageProducts(query));
    }

    /** 编辑回显详情（可查下架） */
    @GetMapping("/{id}")
    public Result<ProductDetailVO> detail(@PathVariable Long id) {
        return Result.ok(adminProductService.getDetail(id));
    }

    /** 新增商品 */
    @PostMapping
    public Result<ProductDetailVO> create(@Valid @RequestBody ProductRequest request) {
        return Result.ok(adminProductService.create(request));
    }

    /** 全量修改（未提交可选字段置缺省） */
    @PutMapping("/{id}")
    public Result<ProductDetailVO> update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return Result.ok(adminProductService.update(id, request));
    }

    /** 上架/下架（幂等：目标=当前直接 200） */
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @Valid @RequestBody ProductStatusRequest request) {
        adminProductService.changeStatus(id, request.getStatus());
        return Result.ok();
    }

    /** 删除（历史订单引用拦截；无引用事务删除+清理购物车引用） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminProductService.delete(id);
        return Result.ok();
    }
}