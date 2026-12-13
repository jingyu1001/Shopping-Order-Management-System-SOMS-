package com.soms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.soms.common.BusinessException;
import com.soms.common.PageResult;
import com.soms.common.ResultCode;
import com.soms.dto.query.AdminProductQuery;
import com.soms.dto.request.ProductRequest;
import com.soms.entity.Category;
import com.soms.entity.CartItem;
import com.soms.entity.OrderItem;
import com.soms.entity.Product;
import com.soms.mapper.CategoryMapper;
import com.soms.mapper.CartItemMapper;
import com.soms.mapper.OrderItemMapper;
import com.soms.mapper.ProductMapper;
import com.soms.service.AdminProductService;
import com.soms.vo.AdminProductListVO;
import com.soms.vo.ProductDetailVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台商品管理实现（契约 §4，文案逐字落地）
 *
 * @author dev-1
 */
@Service
public class AdminProductServiceImpl implements AdminProductService {

    private final ProductMapper productMapper;

    private final CategoryMapper categoryMapper;

    private final OrderItemMapper orderItemMapper;

    private final CartItemMapper cartItemMapper;

    public AdminProductServiceImpl(ProductMapper productMapper, CategoryMapper categoryMapper,
                                   OrderItemMapper orderItemMapper, CartItemMapper cartItemMapper) {
        this.productMapper = productMapper;
        this.categoryMapper = categoryMapper;
        this.orderItemMapper = orderItemMapper;
        this.cartItemMapper = cartItemMapper;
    }

    @Override
    public PageResult<AdminProductListVO> pageProducts(AdminProductQuery query) {
        String keyword = ProductServiceImpl.normalizeKeyword(query.getKeyword());
        if (query.getCategoryId() != null && categoryMapper.selectById(query.getCategoryId()) == null) {
            return PageResult.of(Collections.emptyList(), 0, query.getPage(), query.getSize());
        }
        LambdaQueryWrapper<Product> wrapper = Wrappers.<Product>lambdaQuery()
                .eq(query.getCategoryId() != null, Product::getCategoryId, query.getCategoryId())
                .eq(query.getStatus() != null, Product::getStatus, query.getStatus())
                .like(keyword != null && !keyword.isEmpty(), Product::getName, keyword)
                .orderByDesc(Product::getCreatedAt)
                .orderByDesc(Product::getId);
        Page<Product> page = productMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> categoryNames = loadCategoryNames(page.getRecords());
        List<AdminProductListVO> records = page.getRecords().stream()
                .map(p -> AdminProductListVO.from(p, categoryNames.get(p.getCategoryId())))
                .collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public ProductDetailVO getDetail(Long id) {
        // 管理员视角不隐藏下架（与公开接口语义不同）
        Product product = requireProduct(id);
        return toDetailVO(product);
    }

    @Override
    public ProductDetailVO create(ProductRequest request) {
        requireCategoryExists(request.getCategoryId());
        Product product = new Product();
        applyRequest(product, request);
        productMapper.insert(product);
        return toDetailVO(productMapper.selectById(product.getId()));
    }

    @Override
    public ProductDetailVO update(Long id, ProductRequest request) {
        requireProduct(id);
        requireCategoryExists(request.getCategoryId());
        // 全量更新：未提交的可选字段置缺省（description=null、imageUrl=""、status=1）；
        // MP updateById 忽略 null 字段，故用 UpdateWrapper 显式 set（含 description 置 null）
        LambdaUpdateWrapper<Product> wrapper = Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, id)
                .set(Product::getCategoryId, request.getCategoryId())
                .set(Product::getName, request.getName().trim())
                .set(Product::getDescription, request.getDescription())
                .set(Product::getPrice, request.getPrice())
                .set(Product::getStock, request.getStock())
                .set(Product::getImageUrl, request.getImageUrl() == null ? "" : request.getImageUrl())
                .set(Product::getStatus, request.getStatus() == null ? 1 : request.getStatus());
        productMapper.update(null, wrapper);
        return toDetailVO(productMapper.selectById(id));
    }

    @Override
    public void changeStatus(Long id, Integer status) {
        Product product = requireProduct(id);
        // 幂等：目标状态与当前一致直接返回 200（不报 409）
        if (product.getStatus() != null && product.getStatus().equals(status)) {
            return;
        }
        productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .eq(Product::getId, id)
                .set(Product::getStatus, status));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireProduct(id);
        // 历史订单引用拦截（含任意状态订单）
        Long orderRefCount = orderItemMapper.selectCount(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getProductId, id));
        if (orderRefCount != null && orderRefCount > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该商品存在历史订单，无法删除，建议改为下架");
        }
        // 无引用：事务内物理删除商品并同步清理购物车引用（阶段三复用）
        cartItemMapper.delete(Wrappers.<CartItem>lambdaQuery().eq(CartItem::getProductId, id));
        productMapper.deleteById(id);
    }

    /** 请求字段 → 实体（新增用；缺省值契约 §4.3） */
    private void applyRequest(Product product, ProductRequest request) {
        product.setCategoryId(request.getCategoryId());
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());
        product.setImageUrl(request.getImageUrl() == null ? "" : request.getImageUrl());
        product.setStatus(request.getStatus() == null ? 1 : request.getStatus());
    }

    /** 404「商品不存在」 */
    private Product requireProduct(Long id) {
        Product product = id == null ? null : productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "商品不存在");
        }
        return product;
    }

    /** 400「所选分类不存在」 */
    private void requireCategoryExists(Long categoryId) {
        if (categoryId == null || categoryMapper.selectById(categoryId) == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "所选分类不存在");
        }
    }

    private ProductDetailVO toDetailVO(Product product) {
        Category category = categoryMapper.selectById(product.getCategoryId());
        return ProductDetailVO.from(product, category == null ? null : category.getName());
    }

    private Map<Long, String> loadCategoryNames(List<Product> products) {
        Set<Long> categoryIds = products.stream().map(Product::getCategoryId).collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return categoryMapper.selectBatchIds(categoryIds).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }
}