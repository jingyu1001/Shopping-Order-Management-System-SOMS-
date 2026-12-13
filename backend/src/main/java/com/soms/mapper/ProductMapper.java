package com.soms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.soms.dto.CategoryProductCount;
import com.soms.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    /**
     * 条件扣库存（契约 §0 防超卖）：stock>=qty 才扣，影响行数 0 表示被抢空/不足，
     * 由 Service 抛业务异常整体回滚。行锁天然串行化并发扣减。
     */
    @Update("UPDATE product SET stock = stock - #{qty} WHERE id = #{id} AND stock >= #{qty}")
    int deductStock(@Param("id") Long id, @Param("qty") Integer qty);

    /** 回补库存（取消订单事务内逐项 stock=stock+qty；有订单引用的商品不可删除，故必然存在） */
    @Update("UPDATE product SET stock = stock + #{qty} WHERE id = #{id}")
    int restoreStock(@Param("id") Long id, @Param("qty") Integer qty);

    /**
     * 当前读库存（FOR UPDATE）：扣库存失败回查实时库存用。
     * RR 隔离级别下事务内普通 SELECT 读快照会拿到旧值，锁定读保证「当前库存{stock}」文案为实时值。
     */
    @Select("SELECT stock FROM product WHERE id = #{id} FOR UPDATE")
    Integer selectStockForUpdate(@Param("id") Long id);
}