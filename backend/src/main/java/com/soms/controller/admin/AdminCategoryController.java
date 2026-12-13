package com.soms.controller.admin;

import com.soms.common.Result;
import com.soms.dto.request.CategoryRequest;
import com.soms.service.AdminCategoryService;
import com.soms.vo.AdminCategoryVO;
import com.soms.vo.CategoryVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台分类管理接口（契约 §3，全部需 ADMIN，拦截器统一校验）
 *
 * @author dev-1
 */
@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    private final AdminCategoryService adminCategoryService;

    public AdminCategoryController(AdminCategoryService adminCategoryService) {
        this.adminCategoryService = adminCategoryService;
    }

    /** 全量列表（sortOrder 升序），带 productCount（含下架） */
    @GetMapping
    public Result<List<AdminCategoryVO>> list() {
        return Result.ok(adminCategoryService.listWithCount());
    }

    /** 新增分类 */
    @PostMapping
    public Result<CategoryVO> create(@Valid @RequestBody CategoryRequest request) {
        return Result.ok(adminCategoryService.create(request));
    }

    /** 修改分类 */
    @PutMapping("/{id}")
    public Result<CategoryVO> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return Result.ok(adminCategoryService.update(id, request));
    }

    /** 删除分类（有商品引用含下架 → 400 拦截） */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminCategoryService.delete(id);
        return Result.ok();
    }
}