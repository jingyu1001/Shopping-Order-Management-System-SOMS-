package com.soms.mapper;

import org.apache.ibatis.annotations.Select;

/**
 * 健康检查 Mapper：仅供 /api/db-check 使用
 *
 * <p>注解 SQL 由 MyBatis 预编译执行；阶段一不建实体 Mapper（业务属阶段二~四）。</p>
 *
 * @author dev-1
 */
public interface HealthMapper {

    /** 连通探针：SELECT 1 */
    @Select("SELECT 1")
    Integer ping();

    /** 数据库版本：SELECT VERSION()（如 8.0.44） */
    @Select("SELECT VERSION()")
    String version();
}