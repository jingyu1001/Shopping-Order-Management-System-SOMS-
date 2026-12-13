package com.soms;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SOMS 购物订单管理系统 · 启动类
 *
 * <p>阶段一脚手架：仅 /api/health 与 /api/db-check 两个验收锚点，业务功能后续阶段实现。</p>
 * <p>IDEA 直接运行本类即可（需 JDK 21 与本机 MySQL 8 的 soms 库，建库脚本见 backend/sql/schema.sql）。</p>
 *
 * @author dev-1
 */
@SpringBootApplication
@MapperScan("com.soms.mapper")
public class SomsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SomsApplication.class, args);
    }
}