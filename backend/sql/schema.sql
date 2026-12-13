-- ============================================================
-- SOMS 购物订单管理系统 · 建库建表 + 种子数据（草案 v1.1）
-- 作者：architect ｜ 日期：2026-12-13（v1.1：CR-04 产品 id=4 文案改「简约运动水壶 750ml」适配素材，lead 裁定）
-- 目标环境：MySQL 8.0.44 @ 127.0.0.1:3306（root/123456）
-- 可重复执行：先 DROP 后 CREATE；种子用 INSERT IGNORE（固定主键）
-- 执行方式（路径含中文必须加引号；写库前按章程向 resource-mgr 申请）：
--   & "C:\mysql\mysql-8.0.44\bin\mysql.exe" --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -e "source <本文件绝对路径>"
-- ============================================================

CREATE DATABASE IF NOT EXISTS soms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE soms;

-- 按外键依赖逆序删除
DROP TABLE IF EXISTS order_item;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_item;
DROP TABLE IF EXISTS address;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS user;

-- ------------------------------------------------------------
-- 用户表（role：0=顾客 CUSTOMER，1=管理员 ADMIN；status：1=正常，0=禁用）
-- ------------------------------------------------------------
CREATE TABLE user (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username      VARCHAR(20)  NOT NULL COMMENT '登录名，4~20位字母数字下划线',
  password_hash CHAR(60)     NOT NULL COMMENT 'BCrypt 哈希（60字符），绝不明文',
  nickname      VARCHAR(30)  NOT NULL DEFAULT '' COMMENT '昵称',
  phone         VARCHAR(20)  NULL COMMENT '手机号',
  email         VARCHAR(50)  NULL COMMENT '邮箱',
  role          TINYINT      NOT NULL DEFAULT 0 COMMENT '0顾客 1管理员',
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_role_status (role, status)
) ENGINE=InnoDB COMMENT='用户';

-- ------------------------------------------------------------
-- 商品分类
-- ------------------------------------------------------------
CREATE TABLE category (
  id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  name       VARCHAR(30) NOT NULL COMMENT '分类名',
  sort_order INT         NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_name (name)
) ENGINE=InnoDB COMMENT='商品分类';

-- ------------------------------------------------------------
-- 商品（status：1=上架，0=下架；图片存 URL，不做上传服务）
-- ------------------------------------------------------------
CREATE TABLE product (
  id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  category_id BIGINT        NOT NULL COMMENT '所属分类',
  name        VARCHAR(100)  NOT NULL COMMENT '商品名',
  description TEXT          NULL COMMENT '商品描述',
  price       DECIMAL(10,2) NOT NULL COMMENT '单价（元）',
  stock       INT           NOT NULL DEFAULT 0 COMMENT '库存',
  image_url   VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '主图URL',
  status      TINYINT       NOT NULL DEFAULT 1 COMMENT '1上架 0下架',
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_category_status (category_id, status),
  KEY idx_name (name),
  CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id),
  CONSTRAINT chk_product_price CHECK (price >= 0),
  CONSTRAINT chk_product_stock CHECK (stock >= 0)
) ENGINE=InnoDB COMMENT='商品';

-- ------------------------------------------------------------
-- 购物车项（同一用户同一商品唯一；quantity 上限由应用层按库存校验）
-- ------------------------------------------------------------
CREATE TABLE cart_item (
  id         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id    BIGINT   NOT NULL COMMENT '所属用户',
  product_id BIGINT   NOT NULL COMMENT '商品',
  quantity   INT      NOT NULL DEFAULT 1 COMMENT '数量',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_product (user_id, product_id),
  CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT chk_cart_qty CHECK (quantity > 0)
) ENGINE=InnoDB COMMENT='购物车项';

-- ------------------------------------------------------------
-- 收货地址（每人至多一个默认，应用层事务保证）
-- ------------------------------------------------------------
CREATE TABLE address (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id        BIGINT       NOT NULL COMMENT '所属用户',
  receiver_name  VARCHAR(30)  NOT NULL COMMENT '收货人',
  receiver_phone VARCHAR(20)  NOT NULL COMMENT '收货电话',
  province       VARCHAR(30)  NOT NULL COMMENT '省',
  city           VARCHAR(30)  NOT NULL COMMENT '市',
  district       VARCHAR(30)  NOT NULL COMMENT '区/县',
  detail         VARCHAR(200) NOT NULL COMMENT '详细地址',
  is_default     TINYINT      NOT NULL DEFAULT 0 COMMENT '1默认 0非默认',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_user (user_id),
  CONSTRAINT fk_address_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB COMMENT='收货地址';

-- ------------------------------------------------------------
-- 订单（status：0待支付 10已支付 20已发货 30已完成 40已取消）
-- 状态机：0→10→20→30；0→40（回补库存）；已支付后不可取消（实训裁剪）
-- address_snapshot：下单时地址 JSON 快照，地址删除不影响历史订单
-- ------------------------------------------------------------
CREATE TABLE orders (
  id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_no         VARCHAR(32)   NOT NULL COMMENT '订单号（时间戳+随机数）',
  user_id          BIGINT        NOT NULL COMMENT '下单用户',
  status           TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 10已支付 20已发货 30已完成 40已取消',
  total_amount     DECIMAL(10,2) NOT NULL COMMENT '订单总额',
  address_snapshot JSON          NOT NULL COMMENT '收货地址快照',
  remark           VARCHAR(200)  NULL COMMENT '买家备注',
  pay_time         DATETIME      NULL COMMENT '支付时间',
  ship_time        DATETIME      NULL COMMENT '发货时间',
  finish_time      DATETIME      NULL COMMENT '完成时间',
  cancel_time      DATETIME      NULL COMMENT '取消时间',
  created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下单时间',
  updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_user_status (user_id, status),
  KEY idx_status_created (status, created_at),
  CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES user (id),
  CONSTRAINT chk_orders_amount CHECK (total_amount >= 0)
) ENGINE=InnoDB COMMENT='订单';

-- ------------------------------------------------------------
-- 订单明细（商品名/图/单价快照；product_id 不建物理外键，保历史）
-- ------------------------------------------------------------
CREATE TABLE order_item (
  id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_id      BIGINT        NOT NULL COMMENT '所属订单',
  product_id    BIGINT        NOT NULL COMMENT '商品ID（逻辑引用）',
  product_name  VARCHAR(100)  NOT NULL COMMENT '商品名快照',
  product_image VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '商品图快照',
  unit_price    DECIMAL(10,2) NOT NULL COMMENT '成交单价快照',
  quantity      INT           NOT NULL COMMENT '数量',
  subtotal      DECIMAL(10,2) NOT NULL COMMENT '小计=单价×数量',
  PRIMARY KEY (id),
  KEY idx_order (order_id),
  CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT chk_item_qty CHECK (quantity > 0)
) ENGINE=InnoDB COMMENT='订单明细';

-- ============================================================
-- 种子数据（INSERT IGNORE，可重复执行）
-- ⚠ BCrypt 占位说明：下方 password_hash 为占位符，不是合法 BCrypt 哈希。
--   dev-1 落地脚手架时必须替换为真实哈希，生成方式（任选其一）：
--   a) 后端写一次性 main/测试：new BCryptPasswordEncoder().encode("admin123")
--      （spring-security-crypto，架构 §2 已列依赖），把输出填回本文件；
--   b) 应用启动 CommandLineRunner 检测占位符则自动编码重置（推荐，保证种子可重复执行）。
--   账号约定：管理员 admin / admin123；演示顾客 demo / demo123。
-- ============================================================

INSERT IGNORE INTO user (id, username, password_hash, nickname, role, status) VALUES
  (1, 'admin', '$2a$10$PLACEHOLDER.REPLACE.WITH.BCRYPT(admin123).XXXXXXXXXXXXX', '系统管理员', 1, 1),
  (2, 'demo',  '$2a$10$PLACEHOLDER.REPLACE.WITH.BCRYPT(demo123).XXXXXXXXXXXXX',  '演示顾客',   0, 1);

INSERT IGNORE INTO category (id, name, sort_order) VALUES
  (1, '数码电子', 1),
  (2, '家居生活', 2),
  (3, '图书文具', 3),
  (4, '食品饮料', 4);

INSERT IGNORE INTO product (id, category_id, name, description, price, stock, image_url, status) VALUES
  (1, 1, '无线蓝牙耳机',   '入耳式，续航 24 小时，蓝牙 5.3。',        199.00, 100, '/assets/products/earphone.jpg', 1),
  (2, 1, '机械键盘 87 键', '热插拔轴体，白光背光，有线连接。',        329.00,  50, '/assets/products/keyboard.jpg', 1),
  (3, 1, '便携充电宝 10000mAh', '22.5W 快充，双口输出，可上飞机。',   129.00, 200, '/assets/products/powerbank.jpg', 1),
  (4, 2, '简约运动水壶 750ml', 'Tritan 材质，一键开盖，运动便携。',     59.90, 300, '/assets/products/cup.jpg', 1),
  (5, 2, '桌面收纳盒三件套', '抽屉式分隔，哑光白，书桌整理。',         39.90, 150, '/assets/products/organizer.jpg', 1),
  (6, 3, '软件工程导论（第7版）', '经典教材，实训课程参考书。',        69.00,  80, '/assets/products/se-book.jpg', 1),
  (7, 3, '中性笔 0.5mm 十支装', '速干墨水，黑色，书写顺滑。',          15.00, 500, '/assets/products/pens.jpg', 1),
  (8, 4, '挂耳咖啡 20 包混合装', '中深烘焙，坚果风味，独立包装。',      45.00, 120, '/assets/products/coffee.jpg', 1);

INSERT IGNORE INTO address (id, user_id, receiver_name, receiver_phone, province, city, district, detail, is_default) VALUES
  (1, 2, '演示同学', '13800000000', '广东省', '广州市', '天河区', '示例路 1 号 实训大楼 606', 1);

-- 订单/购物车种子不预置：由测试按 SOMSTEST- 前缀纪律自行构造，结束清理。
