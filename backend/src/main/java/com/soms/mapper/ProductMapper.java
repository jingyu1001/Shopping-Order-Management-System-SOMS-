package com.soms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.soms.dto.CategoryProductCount;
import com.soms.entity.Product;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 商品 Mapper
 *
 * @author dev-1
 */
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 按分类统计商品数（含下架，供后台分类列表 productCount 与删除前置检查）。
     * 注解 SQL 预编译；别名与投影字段 camelCase 对齐。
     */
    @Select("SELECT category_id AS categoryId, COUNT(*) AS productCount FROM product GROUP BY category_id")
    List<CategoryProductCount> countGroupByCategory();
}