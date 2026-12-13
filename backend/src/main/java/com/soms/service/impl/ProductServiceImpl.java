package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.soms.common.BusinessException;
import com.soms.common.PageResult;
import com.soms.common.ResultCode;
import com.soms.dto.query.ProductQuery;
import com.soms.entity.Category;
import com.soms.entity.Product;
import com.soms.mapper.CategoryMapper;
import com.soms.mapper.ProductMapper;
import com.soms.service.ProductService;
import com.soms.vo.ProductDetailVO;
import com.soms.vo.ProductListVO;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 公开商品服务实现（契约 §2.2/§2.3：仅上架；不存在/下架统一 404 防探测）
 *
 * @author dev-1
 */
@Service
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;

    private final CategoryMapper categoryMapper;

    public ProductServiceImpl(ProductMapper productMapper, CategoryMapper categoryMapper) {
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
    }

    @Override
    public PageResult<ProductListVO> pageProducts(ProductQuery query) {
        String keyword = normalizeKeyword(query.getKeyword());
        // 分类不存在→空 records（不报错，前端导航容错）
        if (query.getCategoryId() != null && categoryMapper.selectById(query.getCategoryId()) == null) {
            return PageResult.of(Collections.emptyList(), 0, query.getPage(), query.getSize());
        }
        LambdaQueryWrapper<Product> wrapper = Wrappers.<Product>lambdaQuery()
                .eq(Product::getStatus, 1)
                .eq(query.getCategoryId() != null, Product::getCategoryId, query.getCategoryId())
                .like(keyword != null && !keyword.isEmpty(), Product::getName, keyword)
                .orderByDesc(Product::getCreatedAt)
                .orderByDesc(Product::getId);
        Page<Product> page = productMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> categoryNames = loadCategoryNames(page.getRecords());
        List<ProductListVO> records = page.getRecords().stream()
                .map(p -> ProductListVO.from(p, categoryNames.get(p.getCategoryId())))
                .collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public ProductDetailVO getDetail(Long id) {
        if (id == null || id < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品ID非法");
        }
        Product product = productMapper.selectById(id);
        // 不存在或已下架统一语义（防探测）
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "商品不存在或已下架");
        }
        Category category = categoryMapper.selectById(product.getCategoryId());
        return ProductDetailVO.from(product, category == null ? null : category.getName());
    }

    /**
     * keyword trim；超 50 字符 400；空串视为不筛选（返回 null）。
     * CR-07（契约 §2.2/§4.1）：用户输入通配符 %/_ 转义为字面量，按字面子串匹配。
     * MySQL LIKE 默认转义符为 \，先转义 \ 自身再转义 %/_，随 MP .like() 预编译参数生效；
     * 公开列表与后台列表共用本方法（AdminProductServiceImpl 复用），两处同时生效。
     */
    static String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > 50) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "搜索关键词不能超过50个字符");
        }
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** 批量联查分类名（避免 N+1） */
    private Map<Long, String> loadCategoryNames(List<Product> products) {
        Set<Long> categoryIds = products.stream().map(Product::getCategoryId).collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }
}