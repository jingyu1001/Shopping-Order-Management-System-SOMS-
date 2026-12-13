# ============================================================
# SOMS 阶段四 · 联合 DQ 窗口编排（tester-2）
# 铁律：仅在 resource-mgr-2「批准 DQ-xxxx」后执行；结束由 tester-2 发【释放】。
# 用法：pwsh -File 阶段四_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx"
# 串行：窗口初动态基线（SQL 只读）→ mvn package（含测试 101+重打包 jar）+JaCoCo≥60% 门槛
#       → 启动后端 → 后端 API 黑盒（守卫矩阵/登录联动/stats 三段对账/TC-UM-011）
#       → 启动 vite → 前端 CDP 集成（仪表盘/用户管理/EP 全页面/打磨）
#       → 停进程 → 级联清理（仅 SOMSTEST 前缀）→ 窗口末动态基线三重复核。
# 预算 ≤14 分钟（窗口 15 分钟）；超窗先释放再申请。
# 数据纪律：SOMSTEST_ 用户 / SOMSTEST- 分类商品 / order_no 前缀 SOMSTEST-STAT 造数订单；
#           不动种子（admin/demo 只读登录）、不改种子库存；失败也兜底清理。
# 主人账号 id=284「大鲸鱼」：永不删除/禁用/修改，窗口前后完整性断言；统计 userCount 动态基线。
# ============================================================
param([Parameter(Mandatory = $true)][string]$DqId, [switch]$FixStock, [switch]$SkipMvn, [switch]$OnlyFe)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
if ($DqId -notmatch '^DQ-\d{8}-\d{4}$') { throw "DqId 格式非法，未获批准不得执行！" }

$ws       = "C:\Users\ASUS\Desktop\Shopping Order Management System（SOMS）"
$backend  = Join-Path $ws 'backend'
$frontend = Join-Path $ws 'frontend'
$java     = "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe"
$mysql    = "C:\mysql\mysql-8.0.44\bin\mysql.exe"
$jar      = Join-Path $backend 'target\soms-backend-0.1.0.jar'
$reports  = Join-Path $ws 'docs\test\reports'
$scripts  = Join-Path $ws 'docs\test\scripts'
$SEED_STOCKS = '100,50,200,300,150,80,500,120'
$script:backendPid = $null; $script:vitePid = $null
$script:startedAt = Get-Date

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
  Sql "DELETE oi FROM order_item oi JOIN orders o ON oi.order_id=o.id JOIN user u ON o.user_id=u.id WHERE u.username REGEXP '^SOMSTEST[_-]';" | Out-Null
  Sql "DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE order_no LIKE 'SOMSTEST-STAT%');" | Out-Null
  Sql "DELETE o FROM orders o JOIN user u ON o.user_id=u.id WHERE u.username REGEXP '^SOMSTEST[_-]';" | Out-Null
  Sql "DELETE FROM orders WHERE order_no LIKE 'SOMSTEST-STAT%';" | Out-Null
  Sql "DELETE c FROM cart_item c JOIN user u ON c.user_id=u.id WHERE u.username REGEXP '^SOMSTEST[_-]';" | Out-Null
  Sql "DELETE a FROM address a JOIN user u ON a.user_id=u.id WHERE u.username REGEXP '^SOMSTEST[_-]';" | Out-Null
  Sql "DELETE FROM user WHERE username REGEXP '^SOMSTEST[_-]';" | Out-Null
  Sql "DELETE FROM product WHERE name LIKE 'SOMSTEST-%';" | Out-Null
  Sql "DELETE FROM category WHERE name LIKE 'SOMSTEST-%';" | Out-Null
}
function Get-Baseline {
  $counts = (Sql "SELECT (SELECT COUNT(*) FROM user),(SELECT COUNT(*) FROM category),(SELECT COUNT(*) FROM product),(SELECT COUNT(*) FROM address),(SELECT COUNT(*) FROM cart_item),(SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_item);")
  $counts = (($counts -split "`t") -join ',')
  $customers = [int](Sql "SELECT COUNT(*) FROM user WHERE role=0;")
  $hash = (Sql "SELECT COUNT(*) FROM user WHERE password_hash LIKE '\`$2a\`$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';")
  $stocks = ((Sql "SELECT GROUP_CONCAT(stock ORDER BY id) FROM product WHERE id<=8;") -split "`n") -join ','
  $id284 = (Sql "SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM user WHERE id=284;")
  $somstest = [int](Sql "SELECT (SELECT COUNT(*) FROM user WHERE username REGEXP '^SOMSTEST[_-]')+(SELECT COUNT(*) FROM product WHERE name LIKE 'SOMSTEST-%')+(SELECT COUNT(*) FROM category WHERE name LIKE 'SOMSTEST-%')+(SELECT COUNT(*) FROM orders WHERE order_no LIKE 'SOMSTEST-STAT%');")
  $id284hash = ($id284 -split '\|')[5]
  return [pscustomobject]@{
    counts = $counts; customers = $customers; hash = [int]$hash; stocks = $stocks
    id284 = $id284; id284Hash = $id284hash; somstestResidue = $somstest
  }
}
function Get-CoveragePct {
  $csv = Import-Csv (Join-Path $backend 'target\site\jacoco\jacoco.csv')
  $lm = ($csv | Measure-Object -Property LINE_MISSED -Sum).Sum
  $lc = ($csv | Measure-Object -Property LINE_COVERED -Sum).Sum
  if (($lm + $lc) -eq 0) { return 0 }
  return [math]::Round($lc / ($lm + $lc) * 100, 2)
}

$summary = [ordered]@{ dq = $DqId; startedAt = $script:startedAt.ToString('o'); steps = @(); pass = $false; error = $null }
try {
  Write-Host "=== 阶段四联合窗口编排 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ==="
  foreach ($p in 8080, 5173, 9222) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) { throw "端口 $p 被占用，前置检查失败" }
  }

  # ---- 0. 故障修复（仅当获得批准且检测到 dev-3 断线遗留种子库存扣减时执行；仅原值恢复） ----
  if ($FixStock) {
    $stock1Before = [int](Sql "SELECT stock FROM product WHERE id=1;")
    if ($stock1Before -ne 100) {
      if ($stock1Before -lt 100 -and $stock1Before -ge 99) {
        Sql "UPDATE product SET stock=100 WHERE id=1;" | Out-Null
        $stock1After = [int](Sql "SELECT stock FROM product WHERE id=1;")
        if ($stock1After -ne 100) { throw "种子库存修复失败：id=1 修复后 $stock1After（期望 100）" }
        Write-Host "[FIX] 种子商品 id=1 库存 $stock1Before → 100（dev-3 DQ-0018 断线遗留扣减，仅恢复原值）"
        $summary.steps += [ordered]@{ step = 'fixSeedStock'; from = $stock1Before; to = $stock1After; scope = 'id=1 only' }
      } else {
        throw "种子商品 id=1 库存异常（$stock1Before），超出授权修复范围（仅 99→100 原值恢复），请人工核查"
      }
    }
  }

  # ---- 1. 窗口初动态基线（SQL 只读） ----
  $b0 = Get-Baseline
  Write-Host "[BASELINE-0] counts=$($b0.counts) ｜ customers=$($b0.customers) ｜ hash=$($b0.hash) ｜ residue=$($b0.somstestResidue)"
  Write-Host "[BASELINE-0] stocks=$($b0.stocks) ｜ id284=$($b0.id284.Substring(0, [Math]::Min(60, $b0.id284.Length)))"
  if ($b0.somstestResidue -ne 0) { throw "窗口初存在 SOMSTEST 残留（$($b0.somstestResidue)），dev-3 清理未完成，拒绝启动" }
  if (-not $b0.id284 -or -not $b0.id284.Contains('|user|大鲸鱼|0|1|')) { throw "主人账号 id=284 基线异常，拒绝启动" }
  $expectedCounts = '3,4,8,1,0,0,0'
  $startExpectedOk = ($b0.counts -eq $expectedCounts)
  if (-not $startExpectedOk) { Write-Host "[WARN] 窗口初计数与预期基线 $expectedCounts 不一致：$($b0.counts)（按动态基线继续，终局对比窗口初）" }
  $summary.steps += [ordered]@{ step = 'baseline0'; counts = $b0.counts; customers = $b0.customers; hash = $b0.hash; stocks = $b0.stocks; id284Hash = $b0.id284Hash; residue = $b0.somstestResidue; expectedBaselineOk = $startExpectedOk }

  # ---- 2. mvn package（含测试 101 + 重打包 jar）+ JaCoCo 门槛 ----
  $pct = 0
  if (-not $SkipMvn) {
  $env:JAVA_HOME = 'C:\Users\ASUS\.jdks\ms-21.0.9'
  Push-Location $backend
  $testLog = Join-Path $reports "mvn-package-tester-s4-joint-$DqId.log"
  $ErrorActionPreference = 'Continue'
  $testOut = (mvn -B package 2>&1 | Out-String)
  $ErrorActionPreference = 'Stop'
  $testOut | Set-Content -LiteralPath $testLog -Encoding UTF8
  ($testOut -split "`n" | Select-Object -Last 3) | Write-Host
  $testRaw = $testOut
  Pop-Location
  if ($testRaw -notmatch 'BUILD SUCCESS') { throw "mvn package 未 BUILD SUCCESS" }
  if ($testRaw -notmatch 'Tests run: 101, Failures: 0, Errors: 0, Skipped: 0') { throw "mvn test 非 101/101 全绿（详见日志）" }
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
  Write-Host "[OK] mvn test 101/101 ｜ JaCoCo 行覆盖 $pct% ≥60% ｜ jar 重打包完成"
  $summary.steps += [ordered]@{ step = 'mvn'; tests = '101/101'; jacocoPct = $pct }
  } else {
    Write-Host "[SKIP] 复测窗口不重跑 mvn（DQ-20261213-0020 已完成 101/101 + JaCoCo 96.06% 留痕）"
    $summary.steps += [ordered]@{ step = 'mvn'; skipped = $true; note = '复测窗口复用 DQ-0020 结果（101/101 + JaCoCo 96.06%）' }
  }

  # ---- 3. 启动后端 ----
  if (-not (Test-Path $jar)) { throw "后端 jar 不存在：$jar" }
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput (Join-Path $backend 'target\app-s4-joint-stdout.log') `
       -RedirectStandardError (Join-Path $backend 'target\app-s4-joint-stderr.log') -PassThru -WindowStyle Hidden
  $script:backendPid = $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "后端启动超时" }
  Start-Sleep -Seconds 3
  Write-Host "[OK] 后端 PID=$($script:backendPid)（8080）"

  # ---- 4. 后端 API 黑盒 ----
  $apiOut = Join-Path $reports "阶段四后端API测试结果-$DqId.json"
  if ($OnlyFe) {
    Write-Host "[SKIP] 复测窗口仅重跑前端 CDP（后端 API 22/22 已在同 DQ 窗口通过留痕）"
    $apiExit = 0
    $summary.steps += [ordered]@{ step = 'backendApi'; skipped = $true; note = '复测窗口沿用同 DQ 首轮 22/22 结果' }
  } else {
  node (Join-Path $scripts '阶段四_后端API测试.mjs') --dq $DqId --out $apiOut
  $apiExit = $LASTEXITCODE
  Write-Host "[INFO] API 测试 exit=$apiExit → $apiOut"
  $summary.steps += [ordered]@{ step = 'backendApi'; exit = $apiExit; json = $apiOut }
  }

  # ---- 5. 前端 dev server + CDP 集成 ----
  $v = Start-Process -FilePath "npm.cmd" -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
       -RedirectStandardOutput (Join-Path $frontend 'vite-s4-joint-stdout.log') `
       -RedirectStandardError (Join-Path $frontend 'vite-s4-joint-stderr.log') -PassThru -WindowStyle Hidden
  $script:vitePid = $v.Id
  if (-not (Wait-Port 5173 $true 60)) { throw "vite 启动超时" }
  Start-Sleep -Seconds 2
  $feOut = Join-Path $reports "阶段四前端集成测试结果-$DqId.json"
  node (Join-Path $scripts '阶段四_前端集成测试.mjs') --dq $DqId --out $feOut
  $feExit = $LASTEXITCODE
  Write-Host "[INFO] 前端集成 exit=$feExit → $feOut"
  $summary.steps += [ordered]@{ step = 'frontendCdp'; exit = $feExit; json = $feOut }

  # ---- 6. 停进程 ----
  Stop-All
  Write-Host "[OK] 进程已停，8080/5173 释放"

  # ---- 7. 级联清理（仅 SOMSTEST 前缀）+ 窗口末动态基线 ----
  Invoke-Cleanup
  $b1 = Get-Baseline
  Write-Host "[BASELINE-1] counts=$($b1.counts) ｜ customers=$($b1.customers) ｜ hash=$($b1.hash) ｜ residue=$($b1.somstestResidue)"
  Write-Host "[BASELINE-1] stocks=$($b1.stocks) ｜ id284Hash=$($b1.id284Hash)"
  $checks = [ordered]@{
    countsEqual    = ($b1.counts -eq $b0.counts)
    customersEqual = ($b1.customers -eq $b0.customers)
    hashEqual      = ($b1.hash -eq $b0.hash)
    stocksSeed     = ($b1.stocks -eq $SEED_STOCKS)
    id284Intact    = ($b1.id284 -eq $b0.id284 -and $b1.id284Hash -eq $b0.id284Hash)
    residueZero    = ($b1.somstestResidue -eq 0)
  }
  Write-Host "[BASELINE-CHECK] $($checks | ConvertTo-Json -Compress)"
  $baselineOk = ($checks.Values -notcontains $false)
  $summary.steps += [ordered]@{ step = 'baseline1'; counts = $b1.counts; customers = $b1.customers; hash = $b1.hash; stocks = $b1.stocks; id284Hash = $b1.id284Hash; residue = $b1.somstestResidue; checks = $checks }

  # ---- 8. 证据落盘 + 判定 ----
  $elapsed = [math]::Round(((Get-Date) - $script:startedAt).TotalMinutes, 1)
  $summary.pass = ($baselineOk -and $apiExit -eq 0 -and $feExit -eq 0)
  $summary.endedAt = (Get-Date).ToString('o')
  $summary.elapsedMinutes = $elapsed
  $summary.baselineOk = $baselineOk
  $summary.apiExit = $apiExit
  $summary.feExit = $feExit
  $summary.jacocoPct = $pct
  $summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $reports "阶段四联合窗口证据-$DqId.json") -Encoding UTF8
  if (-not $baselineOk) { throw "窗口末基线核对未通过：$($checks | ConvertTo-Json -Compress)" }
  if ($apiExit -ne 0 -or $feExit -ne 0) { throw "存在失败项（API exit=$apiExit / FE exit=$feExit），走缺陷单流程，详见结果 JSON" }
  Write-Host "=== 阶段四联合窗口全部通过 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ｜ 用时 $elapsed 分钟 ｜ 请 tester-2 立即发【释放】 ==="
}
catch {
  $msg = $_.Exception.Message
  Write-Host "=== 联合窗口中止：$msg ===" -ForegroundColor Red
  Stop-All
  try { Invoke-Cleanup } catch {}
  try {
    $summary.error = $msg
    $summary.endedAt = (Get-Date).ToString('o')
    $summary.elapsedMinutes = [math]::Round(((Get-Date) - $script:startedAt).TotalMinutes, 1)
    $summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $reports "阶段四联合窗口证据-$DqId.json") -Encoding UTF8
  } catch {}
  exit 1
}
finally { Stop-All }
exit 0
