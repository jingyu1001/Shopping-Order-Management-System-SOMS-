// 临时只读核查脚本（不写库、不启动服务）：验证阶段四测试脚本 SQL 片段语法与窗口前基线
import { execFileSync } from 'node:child_process'
const MYSQL = 'C:\\mysql\\mysql-8.0.44\\bin\\mysql.exe'
const sql = (q) => execFileSync(MYSQL, ['--host=127.0.0.1', '--user=root', '--password=123456',
  '--default-character-set=utf8mb4', '--database=soms', '-N', '-B', '-e', q],
{ encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
const out = {}
out.counts = sql('SELECT (SELECT COUNT(*) FROM user),(SELECT COUNT(*) FROM category),(SELECT COUNT(*) FROM product),(SELECT COUNT(*) FROM address),(SELECT COUNT(*) FROM cart_item),(SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_item);')
out.customers = sql('SELECT COUNT(*) FROM user WHERE role=0;')
out.hash = sql("SELECT COUNT(*) FROM user WHERE password_hash LIKE '$2a$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';")
out.stocks = sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM product WHERE id<=8;')
out.id284 = sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM user WHERE id=284;").split('|').slice(0, 5).join('|') + '|hash..'
out.residue = sql("SELECT (SELECT COUNT(*) FROM user WHERE username REGEXP '^SOMSTEST[_-]')+(SELECT COUNT(*) FROM product WHERE name LIKE 'SOMSTEST-%')+(SELECT COUNT(*) FROM category WHERE name LIKE 'SOMSTEST-%')+(SELECT COUNT(*) FROM orders WHERE order_no LIKE 'SOMSTEST-STAT%');")
out.dist = sql('SELECT status,COUNT(*) FROM orders GROUP BY status;').split('\n').join(';')
out.today = sql('SELECT COUNT(*),COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= CURDATE();')
out.todaySales = sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= CURDATE() AND status IN (10,20,30);')
out.totalSales = sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE status IN (10,20,30);')
out.productCount = sql('SELECT COUNT(*) FROM product;')
out.adminStatus = sql('SELECT CONCAT_WS("|",id,username,role,status) FROM user WHERE id=1;')
out.jsonLiteral = sql('SELECT CAST(\'{"receiverName":"SOMSTEST-统计","detail":"统计路 1 号"}\' AS JSON);')
console.log(JSON.stringify(out, null, 1))
