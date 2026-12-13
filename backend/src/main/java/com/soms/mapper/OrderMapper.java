package com.soms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.soms.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 订单 Mapper：状态守卫 UPDATE（契约 §0：WHERE status=旧值，影响行数 0 回查区分 404/409）
 *
 * <p>顾客动作带 user_id 条件（归属统一 404 防探测）；发货为管理动作无 user_id 条件。
 * 时间统一 NOW() 由 DB 记录，避免应用时钟偏差。</p>
 *
 * @author dev-1
 */
public interface OrderMapper extends BaseMapper<Order> {

    /** 支付守卫：仅 0→10，记 pay_time */
    @Update("UPDATE orders SET status = 10, pay_time = NOW() WHERE id = #{id} AND user_id = #{userId} AND status = 0")
    int markPaid(@Param("id") Long id, @Param("userId") Long userId);

    /** 取消守卫：仅 0→40，记 cancel_time（回补库存在 Service 事务内） */
    @Update("UPDATE orders SET status = 40, cancel_time = NOW() WHERE id = #{id} AND user_id = #{userId} AND status = 0")
    int markCancelled(@Param("id") Long id, @Param("userId") Long userId);

    /** 发货守卫：仅 10→20，记 ship_time（管理动作，无 user_id 条件） */
    @Update("UPDATE orders SET status = 20, ship_time = NOW() WHERE id = #{id} AND status = 10")
    int markShipped(@Param("id") Long id);

    /** 收货守卫：仅 20→30，记 finish_time */
    @Update("UPDATE orders SET status = 30, finish_time = NOW() WHERE id = #{id} AND user_id = #{userId} AND status = 20")
    int markFinished(@Param("id") Long id, @Param("userId") Long userId);
}