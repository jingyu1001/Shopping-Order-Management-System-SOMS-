package com.soms.controller;

import com.soms.common.PageResult;
import com.soms.common.Result;
import com.soms.dto.query.ProductQuery;
import com.soms.service.ProductService;
import com.soms.vo.ProductDetailVO;
import com.soms.vo.ProductListVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 公开商品接口（契约 §2.2/§2.3，白名单，仅上架）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** 分页列表：page 默认 1、size 默认 12；categoryId 不存在→空 records */
    @GetMapping
    public Result<PageResult<ProductListVO>> page(@Valid ProductQuery query) {
        return Result.ok(productService.pageProducts(query));
    }

    /** 详情：不存在/下架统一 404「商品不存在或已下架」 */
    @GetMapping("/{id}")
    public Result<ProductDetailVO> detail(@PathVariable Long id) {
        return Result.ok(productService.getDetail(id));
    }

    /**
     * 路径参数类型不匹配（如 /api/products/abc）→ 400「商品ID非法」（契约 §2.3）。
     * 控制器局部处理器优先于全局 advice 的同类型/兜底处理器。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleIdTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(400, "商品ID非法");
    }
}