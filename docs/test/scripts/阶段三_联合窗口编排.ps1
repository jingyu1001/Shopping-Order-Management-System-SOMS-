# ============================================================
# SOMS 阶段三 · 联合 DQ 窗口编排（tester）
# 铁律：仅在 resource-mgr「批准 DQ-xxxx」后执行；结束由 tester 发【释放】。
# 用法：pwsh -File 阶段三_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx"
# 串行：mvn package（含测试 89+重打包 jar）+JaCoCo≥60% 门槛 → 启动后端 → API 黑盒
#       → 启动 vite → 前端 CDP 集成 → 停进程 → 级联清理+基线断言（含种子库存原值）。
# 预算 ≤14 分钟（窗口 15 分钟）；超窗先释放再申请。
# 保留实例约束历史留痕：2026-12-13 14:35~15:17 曾为主人体验保留实例（8080 pid=30952/5173 pid=12512）；
#   15:17 主人下令关闭、lead 按 PID 停止、保护解除（resource-mgr 通告）。端口预检/Stop-All 照旧：
#   预检占用即安全中止；Stop-All 仅停本编排自启的 PID，绝不按名批量杀。
# 数据纪律：SOMSTEST_ / SOMSTEST- 前缀；订单按 SOMSTEST_ 用户归属级联清理（lead 已批）；
#           不动种子（admin 只读登录）；失败也兜底清理。
# ⚠ 基线常量口径警示（2026-12-13 14:38 基线更新）：'2,4,8,1,0,0,0'/hash=2 为 DQ-0015 时点口径；
#   主人账号 id=284（user/大鲸鱼）注册后新基线 3/4/8/1/0/0/0、hash=3。复跑/阶段四复用须改动态基线
#   （窗口初 SELECT COUNT 取数），清理只匹配 SOMSTEST 前缀，严禁对 id=284 任何写操作。
# ============================================================
param([Parameter(Mandatory = $true)][string]$DqId)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
if ($DqId -notmatch '^DQ-\d{8}-\d{4}$') { throw "DqId 格式非法，未获批准不得执行！" }

$ws      = "C:\Users\ASUS\Desktop\Shopping Order Management System（SOMS）"
$backend = Join-Path $ws 'backend'
$frontend= Join-Path $ws 'frontend'
$java    = "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe"
$mysql   = "C:\mysql\mysql-8.0.44\bin\mysql.exe"
$jar     = Join-Path $backend 'target\soms-backend-0.1.0.jar'
$reports = Join-Path $ws 'docs\test\reports'
$scripts = Join-Path $ws 'docs\test\scripts'
$backendPid = $null; $vitePid = $null
$SEED_STOCKS = '100,50,200,300,150,80,500,120'

function Wait-Port([int]$Port, [bool]$Up, [int]$TimeoutSec = 60) {
  $deadline = (Get-Date).AddSeconds($TimeoutSec)
  while ((Get-Date) -lt $deadline) {
    $c = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if ($Up -and $c) { return $true }
    if (-not $Up -and -not $c) { return $true }
    Start-Sleep -Milliseconds 400
  }
  return $false
}
function Sql([string]$Query) {
  $ErrorActionPreference = 'Continue'
  $out = & $mysql --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 --database=soms -N -B -e $Query 2>$null
  $code = $LASTEXITCODE
  if ($code -ne 0) { throw "mysql 查询失败（exit=$code）：$Query" }
  return $out
}
function Stop-All {
  if ($script:vitePid)    { taskkill /PID $script:vitePid /T /F 2>$null | Out-Null; $script:vitePid = $null }
  if ($script:backendPid) { Stop-Process -Id $script:backendPid -Force -ErrorAction SilentlyContinue; $script:backendPid = $null }
  [void](Wait-Port 8080 $false 30); [void](Wait-Port 5173 $false 30)
}
function Invoke-Cleanup {
  $ErrorActionPreference = 'Continue'
  Sql "DELETE oi FROM order_item oi JOIN orders o ON oi.order_id=o.id JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\_%';" | Out-Null
  Sql "DELETE o FROM orders o JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\_%';" | Out-Null
  Sql "DELETE c FROM cart_item c JOIN user u ON c.user_id=u.id WHERE u.username LIKE 'SOMSTEST\_%';" | Out-Null
  Sql "DELETE a FROM address a JOIN user u ON a.user_id=u.id WHERE u.username LIKE 'SOMSTEST\_%';" | Out-Null
  Sql "DELETE FROM user WHERE username LIKE 'SOMSTEST\_%' OR username LIKE 'T3%' OR username LIKE 'T4%';" | Out-Null
  Sql "DELETE FROM product WHERE name LIKE 'SOMSTEST-%';" | Out-Null
  Sql "DELETE FROM category WHERE name LIKE 'SOMSTEST-%';" | Out-Null
}
function Get-CoveragePct {
  $csv = Import-Csv (Join-Path $backend 'target\site\jacoco\jacoco.csv')
  $lm = ($csv | Measure-Object -Property LINE_MISSED -Sum).Sum
  $lc = ($csv | Measure-Object -Property LINE_COVERED -Sum).Sum
  if (($lm + $lc) -eq 0) { return 0 }
  return [math]::Round($lc / ($lm + $lc) * 100, 2)
}

try {
  Write-Host "=== 阶段三联合窗口编排 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ==="
  foreach ($p in 8080, 5173, 9222) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) { throw "端口 $p 被占用，前置检查失败" }
  }

  # ---- 1. mvn package（含测试 89 + 重打包 jar，确保 v1.1 对齐代码在产物中）+ JaCoCo 门槛 ----
  Push-Location $backend
  $testLog = Join-Path $reports 'mvn-package-tester-s3-joint.log'
  $ErrorActionPreference = 'Continue'
  mvn -B package 2>&1 | Tee-Object -FilePath $testLog | Select-Object -Last 4
  $ErrorActionPreference = 'Stop'
  $testRaw = Get-Content $testLog -Raw -Encoding UTF8
  Pop-Location
  if ($testRaw -notmatch 'BUILD SUCCESS') { throw "mvn package 未 BUILD SUCCESS" }
  if ($testRaw -notmatch 'Tests run: 89, Failures: 0, Errors: 0, Skipped: 0') { throw "mvn test 非 89/89 全绿（详见日志）" }
  $pct = Get-CoveragePct
  if ($pct -lt 60) {
    Write-Host "[WARN] 覆盖率 $pct% 异常偏低，按竞态预案单独重出报告"
    Push-Location $backend
    $ErrorActionPreference = 'Continue'
    mvn -B jacoco:report 2>&1 | Select-Object -Last 2
    $ErrorActionPreference = 'Stop'
    Pop-Location
    $pct = Get-CoveragePct
  }
  if ($pct -lt 60) { throw "JaCoCo 整体行覆盖 $pct% < 60% 硬指标" }
  Write-Host "[OK] mvn test 89/89 ｜ JaCoCo 行覆盖 $pct% ≥60% ｜ jar 重打包完成"

  # ---- 2. 启动后端 ----
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput (Join-Path $backend 'target\app-s3-joint-stdout.log') `
       -RedirectStandardError (Join-Path $backend 'target\app-s3-joint-stderr.log') -PassThru -WindowStyle Hidden
  $backendPid = $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "后端启动超时" }
  Start-Sleep -Seconds 3
  Write-Host "[OK] 后端 PID=$backendPid（8080）"

  # ---- 3. 后端 API 黑盒（矩阵/并发≥3轮/快照/购物车/地址/后台订单/v1.1/级联清理） ----
  node (Join-Path $scripts '阶段三_后端API测试.mjs') --dq $DqId --out (Join-Path $reports "阶段三后端API测试结果-$DqId.json")
  $apiExit = $LASTEXITCODE
  Write-Host "[INFO] API 测试 exit=$apiExit"

  # ---- 4. 前端 dev server + CDP 集成 ----
  $v = Start-Process -FilePath "npm.cmd" -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
       -RedirectStandardOutput (Join-Path $frontend 'vite-s3-joint-stdout.log') `
       -RedirectStandardError (Join-Path $frontend 'vite-s3-joint-stderr.log') -PassThru -WindowStyle Hidden
  $vitePid = $v.Id
  if (-not (Wait-Port 5173 $true 60)) { throw "vite 启动超时" }
  node (Join-Path $scripts '阶段三_前端集成测试.mjs') --dq $DqId --out (Join-Path $reports "阶段三前端集成测试结果-$DqId.json")
  $feExit = $LASTEXITCODE
  Write-Host "[INFO] 前端集成 exit=$feExit"

  # ---- 5. 停进程 ----
  Stop-All
  Write-Host "[OK] 进程已停，8080/5173 释放"

  # ---- 6. 级联清理（CDP 构造数据）+ 基线断言 ----
  Invoke-Cleanup
  $counts = ((Sql "SELECT (SELECT COUNT(*) FROM user),(SELECT COUNT(*) FROM category),(SELECT COUNT(*) FROM product),(SELECT COUNT(*) FROM address),(SELECT COUNT(*) FROM cart_item),(SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_item);") -split "`t") -join ','
  $stocks = (Sql "SELECT stock FROM product ORDER BY id;") -split "`n" -join ','
  $hash = Sql "SELECT COUNT(*) FROM user WHERE password_hash LIKE '\$2a\$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';"
  $name4 = Sql "SELECT name FROM product WHERE id=4;"
  $residue = Sql "SELECT (SELECT COUNT(*) FROM user WHERE username LIKE 'SOMSTEST%' OR username LIKE 'T3%' OR username LIKE 'T4%')+(SELECT COUNT(*) FROM product WHERE name LIKE 'SOMSTEST%')+(SELECT COUNT(*) FROM category WHERE name LIKE 'SOMSTEST%');"
  Write-Host "[基线] counts=$counts ｜ stocks=$stocks ｜ hash=$hash/2 ｜ id4=$name4 ｜ residue=$residue"
  $baselineOk = ($counts -eq '2,4,8,1,0,0,0') -and ($stocks -eq $SEED_STOCKS) -and ([int]$hash -eq 2) -and ($name4 -eq '简约运动水壶 750ml') -and ([int]$residue -eq 0)
  if (-not $baselineOk) { throw "基线核对未通过" }

  if ($apiExit -ne 0 -or $feExit -ne 0) { throw "存在失败项（API exit=$apiExit / FE exit=$feExit），走缺陷单流程，详见结果 JSON" }
  Write-Host "=== 阶段三联合窗口全部通过 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ｜ 请 tester 立即发【释放】 ==="
}
catch {
  Write-Host "=== 联合窗口中止：$($_.Exception.Message) ===" -ForegroundColor Red
  Stop-All
  try { Invoke-Cleanup } catch {}
  exit 1
}
finally { Stop-All }
exit 0
