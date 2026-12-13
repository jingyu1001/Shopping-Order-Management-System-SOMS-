// ==========================================================================
// 首页种子常量（阶段一占位数据，dev-2 边界）
// 来源：backend/sql/schema.sql v1.1 种子数据（CR-04 已同步），字段与 schema 一致（名/价/分类）。
// 纪律：阶段一不做真实业务数据流；本文件仅供首页静态渲染与本地过滤。
// TODO 阶段二：分类改 GET /api/categories；商品改 GET /api/products?page=&size=&categoryId=&keyword=
// 图片字段留空：素材 A3 未到位，一律走灰色占位块；到位后 imageUrl 对应 /assets/products/*.jpg
// ==========================================================================

// 4 个分类（与 schema.sql category 种子一致）
export const SEED_CATEGORIES = [
  { id: 1, name: '数码电子', sortOrder: 1 },
  { id: 2, name: '家居生活', sortOrder: 2 },
  { id: 3, name: '图书文具', sortOrder: 3 },
  { id: 4, name: '食品饮料', sortOrder: 4 }
]

// 8 个种子商品（与 schema.sql product 种子一致；只含上架商品）
export const SEED_PRODUCTS = [
  { id: 1, categoryId: 1, name: '无线蓝牙耳机', price: 199.0, imageUrl: '' },
  { id: 2, categoryId: 1, name: '机械键盘 87 键', price: 329.0, imageUrl: '' },
  { id: 3, categoryId: 1, name: '便携充电宝 10000mAh', price: 129.0, imageUrl: '' },
  { id: 4, categoryId: 2, name: '简约运动水壶 750ml', price: 59.9, imageUrl: '' }, // CR-04（schema v1.1）：文案适配素材，price/图路径不变
  { id: 5, categoryId: 2, name: '桌面收纳盒三件套', price: 39.9, imageUrl: '' },
  { id: 6, categoryId: 3, name: '软件工程导论（第7版）', price: 69.0, imageUrl: '' },
  { id: 7, categoryId: 3, name: '中性笔 0.5mm 十支装', price: 15.0, imageUrl: '' },
  { id: 8, categoryId: 4, name: '挂耳咖啡 20 包混合装', price: 45.0, imageUrl: '' }
]