package com.soms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.soms.common.BusinessException;
import com.soms.common.ResultCode;
import com.soms.dto.CategoryProductCount;
import com.soms.dto.request.CategoryRequest;
import com.soms.entity.Category;
import com.soms.entity.Product;
import com.soms.mapper.CategoryMapper;
import com.soms.mapper.ProductMapper;
import com.soms.service.AdminCategoryService;
import com.soms.vo.AdminCategoryVO;
import com.soms.vo.CategoryVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 后台分类管理实现（契约 §3，文案逐字落地）
 *
 * @author dev-1
 */
@Service
public class AdminCategoryServiceImpl implements AdminCategoryService {

    private final CategoryMapper categoryMapper;

    private final ProductMapper productMapper;

    public AdminCategoryServiceImpl(CategoryMapper categoryMapper, ProductMapper productMapper) {
        this.categoryMapper = categoryMapper;
        this.productMapper = productMapper;
    }

    @Override
    public List<AdminCategoryVO> listWithCount() {
        List<Category> categories = categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getId));
        // 一次 GROUP BY 拿全部分类商品数（含下架），避免 N+1
        Map<Long, Long> counts = productMapper.countGroupByCategory().stream()
                .collect(Collectors.toMap(CategoryProductCount::getCategoryId,
                        CategoryProductCount::getProductCount, (a, b) -> a));
        return categories.stream()
                .map(c -> AdminCategoryVO.from(c, counts.getOrDefault(c.getId(), 0L)))
                .collect(Collectors.toList());
    }

    @Override
    public CategoryVO create(CategoryRequest request) {
        String name = request.getName().trim();
        checkDuplicateName(name, null);
        Category category = new Category();
        category.setName(name);
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException e) {
            // 并发新增唯一索引兜底
            throw new BusinessException(ResultCode.BAD_REQUEST, "分类名已存在");
        }
        return CategoryVO.from(category);
    }

    @Override
    public CategoryVO update(Long id, CategoryRequest request) {
        Category category = requireCategory(id);
        String name = request.getName().trim();
        checkDuplicateName(name, id);
        category.setName(name);
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        try {
            categoryMapper.updateById(category);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "分类名已存在");
        }
        return CategoryVO.from(category);
    }

    @Override
    public void delete(Long id) {
        requireCategory(id);
        // 引用拦截：含下架商品
        Long productCount = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getCategoryId, id));
        if (productCount != null && productCount > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该分类下存在商品，无法删除，请先移除或转移商品");
        }
        categoryMapper.deleteById(id);
    }

    /** 404「分类不存在」 */
    private Category requireCategory(Long id) {
        Category category = id == null ? null : categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "分类不存在");
        }
        return category;
    }

    /** 重名检查（排除自身），400「分类名已存在」 */
    private void checkDuplicateName(String name, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                .eq(Category::getName, name)
                .ne(excludeId != null, Category::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "分类名已存在");
        }
    }
}