# ============================================================
# SOMS 阶段五 · 全系统集成测试联合窗口编排（tester-2）
# 铁律：仅在 resource-mgr-2「批准 DQ-xxxx」后执行；结束由 tester-2 发【释放】。
# 用法：
#   pwsh -File 阶段五_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx" -Phase All
#   pwsh -File 阶段五_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx" -Phase Api   # 仅后端集成（含 mvn 101+JaCoCo）
#   pwsh -File 阶段五_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx" -Phase Fe    # 仅前端三视角 CDP
# 串行：窗口初动态基线 →（Api）mvn package 101+JaCoCo 门槛+重打包 jar → 启动后端 → 阶段二/三/四接口集成
#       →（Fe）启动 vite → 阶段二/三/四前端视角 CDP → 停进程 → 级联清理（SOMSTEST 双前缀+临时标记）
#       → 窗口末动态基线三重复核。
# 数据纪律：SOMSTEST_ 用户 / SOMSTEST- 分类商品 / SOMSTEST-STAT 造数订单 / 3~4 位临时标记 T3/T4（阶段二 lead 已批，
#           阶段五 DQ 申请已列明）；不动种子（admin/demo 只读登录）、不改种子库存；失败也兜底清理。
# 主人账号 id=284「大鲸鱼」：永不删除/禁用/修改，窗口前后完整性断言；统计 userCount 动态基线。
# ============================================================
param([Parameter(Mandatory = $true)][string]$DqId,
  [ValidateSet('Api', 'Fe', 'All')][string]$Phase = 'All',
  [switch]$SkipMvn, [switch]$FixStock)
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
function Start-Backend {
  if (-not (Test-Path $jar)) { throw "后端 jar 不存在：$jar" }
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput (Join-Path $backend 'target\app-s5-joint-stdout.log') `
       -RedirectStandardError (Join-Path $backend 'target\app-s5-joint-stderr.log') -PassThru -WindowStyle Hidden
  $script:backendPid = $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "后端启动超时" }
  Start-Sleep -Seconds 3
  Write-Host "[OK] 后端 PID=$($script:backendPid)（8080）"
}
function Start-Vite {
  $v = Start-Process -FilePath "npm.cmd" -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
       -RedirectStandardOutput (Join-Path $frontend 'vite-s5-joint-stdout.log') `
       -RedirectStandardError (Join-Path $frontend 'vite-s5-joint-stderr.log') -PassThru -WindowStyle Hidden
  $script:vitePid = $v.Id
  if (-not (Wait-Port 5173 $true 60)) { throw "vite 启动超时" }
  Start-Sleep -Seconds 2
  Write-Host "[OK] vite PID=$($script:vitePid)（5173）"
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
  # 阶段二 3~4 位纯边界临时标记：仅在 API2 结果 JSON 明确列出时精确清理（不扩大匹配）
  $api2Json = Join-Path $reports "阶段五后端集成_阶段二接口结果-$DqId.json"
  if (Test-Path $api2Json) {
    try {
      $j = Get-Content -LiteralPath $api2Json -Raw -Encoding UTF8 | ConvertFrom-Json
      $markers = @($j.tempMarkers | Where-Object { $_ -match '^T[34][0-9a-fA-F]{0,2}$' })
      if ($markers.Count -gt 0) {
        $list = ($markers | ForEach-Object { "'$($_.Replace("'", "''"))'" }) -join ','
        Sql "DELETE c FROM cart_item c JOIN user u ON c.user_id=u.id WHERE u.username IN ($list);" | Out-Null
        Sql "DELETE a FROM address a JOIN user u ON a.user_id=u.id WHERE u.username IN ($list);" | Out-Null
        Sql "DELETE FROM user WHERE username IN ($list);" | Out-Null
        Write-Host "[CLEANUP] 临时标记已精确清理：$list"
      }
    } catch { Write-Host "[WARN] 临时标记解析失败：$($_.Exception.Message)" }
  }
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

$summary = [ordered]@{ dq = $DqId; phase = $Phase; startedAt = $script:startedAt.ToString('o'); steps = @(); exits = [ordered]@{}; pass = $false; error = $null }
try {
  Write-Host "=== 阶段五联合窗口编排 ｜ $DqId ｜ Phase=$Phase ｜ $(Get-Date -Format 'HH:mm:ss') ==="
  foreach ($p in 8080, 5173, 9222) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) { throw "端口 $p 被占用，前置检查失败" }
  }

  # ---- 0. 故障修复（仅批准且检测到 dev-3 遗留扣减时；仅 id=1 一行） ----
  if ($FixStock) {
    $s1 = [int](Sql "SELECT stock FROM product WHERE id=1;")
    if ($s1 -ne 100) {
      Sql "UPDATE product SET stock=100 WHERE id=1;" | Out-Null
      Write-Host "[FIX] 种子商品 id=1 库存 $s1 → 100（仅恢复原值）"
      $summary.steps += [ordered]@{ step = 'fixSeedStock'; from = $s1; to = 100 }
    }
  }

  # ---- 1. 窗口初动态基线 ----
  $b0 = Get-Baseline
  Write-Host "[BASELINE-0] counts=$($b0.counts) ｜ customers=$($b0.customers) ｜ hash=$($b0.hash) ｜ residue=$($b0.somstestResidue)"
  Write-Host "[BASELINE-0] stocks=$($b0.stocks)"
  if ($b0.somstestResidue -ne 0) { throw "窗口初存在 SOMSTEST 残留（$($b0.somstestResidue)），拒绝启动" }
  if (-not $b0.id284 -or -not $b0.id284.Contains('|user|大鲸鱼|0|1|')) { throw "主人账号 id=284 基线异常，拒绝启动" }
  $expectedCounts = '3,4,8,1,0,0,0'
  $startExpectedOk = ($b0.counts -eq $expectedCounts)
  if (-not $startExpectedOk) { Write-Host "[WARN] 窗口初计数与预期基线 $expectedCounts 不一致：$($b0.counts)" }
  if ($b0.stocks -ne $SEED_STOCKS) { throw "窗口初种子库存非原值：$($b0.stocks)，拒绝启动" }
  $summary.steps += [ordered]@{ step = 'baseline0'; counts = $b0.counts; customers = $b0.customers; hash = $b0.hash; stocks = $b0.stocks; id284Hash = $b0.id284Hash; residue = $b0.somstestResidue; expectedBaselineOk = $startExpectedOk }

  # ---- 2. 后端集成段（Api/All） ----
  if ($Phase -eq 'Api' -or $Phase -eq 'All') {
    $pct = 0
    if (-not $SkipMvn) {
      $env:JAVA_HOME = 'C:\Users\ASUS\.jdks\ms-21.0.9'
      Push-Location $backend
      $testLog = Join-Path $reports "mvn-package-tester-s5-joint-$DqId.log"
      $ErrorActionPreference = 'Continue'
      $testOut = (mvn -B package 2>&1 | Out-String)
      $ErrorActionPreference = 'Stop'
      $testOut | Set-Content -LiteralPath $testLog -Encoding UTF8
      ($testOut -split "`n" | Select-Object -Last 3) | Write-Host
      Pop-Location
      if ($testOut -notmatch 'BUILD SUCCESS') { throw "mvn package 未 BUILD SUCCESS" }
      if ($testOut -notmatch 'Tests run: 101, Failures: 0, Errors: 0, Skipped: 0') { throw "mvn test 非 101/101 全绿（详见日志）" }
      $pct = Get-CoveragePct
      if ($pct -lt 60) {
        Write-Host "[WARN] 覆盖率 $pct% 偏低，按竞态预案单独重出报告"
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
      $summary.jacocoPct = $pct
      $summary.mvnLog = $testLog
    } else {
      Write-Host "[SKIP] 不重跑 mvn（复用已留痕的 101/101+覆盖率结果）"
      $summary.steps += [ordered]@{ step = 'mvn'; skipped = $true }
    }

    Start-Backend
    $apiRuns = @(
      @{ file = '阶段五_后端集成_阶段二接口.mjs'; out = "阶段五后端集成_阶段二接口结果-$DqId.json"; key = 'api2' },
      @{ file = '阶段五_后端集成_阶段三接口.mjs'; out = "阶段五后端集成_阶段三接口结果-$DqId.json"; key = 'api3' },
      @{ file = '阶段五_后端集成_阶段四接口.mjs'; out = "阶段五后端集成_阶段四接口结果-$DqId.json"; key = 'api4' }
    )
    foreach ($r in $apiRuns) {
      $outPath = Join-Path $reports $r.out
      node (Join-Path $scripts $r.file) --dq $DqId --out $outPath
      $code = $LASTEXITCODE
      Write-Host "[INFO] $($r.key) exit=$code → $outPath"
      $summary.exits[$r.key] = $code
      $summary.steps += [ordered]@{ step = $r.key; exit = $code; json = $outPath }
    }
  }

  # ---- 3. 前端集成段（Fe/All） ----
  if ($Phase -eq 'Fe' -or $Phase -eq 'All') {
    if (-not $script:backendPid) { Start-Backend }
    Start-Vite
    $feRuns = @(
      @{ file = '阶段五_前端集成_阶段二视角.mjs'; out = "阶段五前端集成_阶段二视角结果-$DqId.json"; key = 'fe2' },
      @{ file = '阶段五_前端集成_阶段三视角.mjs'; out = "阶段五前端集成_阶段三视角结果-$DqId.json"; key = 'fe3' },
      @{ file = '阶段五_前端集成_阶段四视角.mjs'; out = "阶段五前端集成_阶段四视角结果-$DqId.json"; key = 'fe4' }
    )
    foreach ($r in $feRuns) {
      $outPath = Join-Path $reports $r.out
      node (Join-Path $scripts $r.file) --dq $DqId --out $outPath
      $code = $LASTEXITCODE
      Write-Host "[INFO] $($r.key) exit=$code → $outPath"
      $summary.exits[$r.key] = $code
      $summary.steps += [ordered]@{ step = $r.key; exit = $code; json = $outPath }
      Start-Sleep -Seconds 4
    }
  }

  # ---- 4. 停进程 ----
  Stop-All
  Write-Host "[OK] 进程已停，8080/5173 释放"

  # ---- 5. 级联清理 + 窗口末动态基线 ----
  Invoke-Cleanup
  $b1 = Get-Baseline
  Write-Host "[BASELINE-1] counts=$($b1.counts) ｜ customers=$($b1.customers) ｜ hash=$($b1.hash) ｜ residue=$($b1.somstestResidue)"
  Write-Host "[BASELINE-1] stocks=$($b1.stocks)"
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

  # ---- 6. 证据落盘 + 判定 ----
  $elapsed = [math]::Round(((Get-Date) - $script:startedAt).TotalMinutes, 1)
  $failExits = @($summary.exits.Values | Where-Object { $_ -ne 0 })
  $summary.pass = ($baselineOk -and $failExits.Count -eq 0)
  $summary.endedAt = (Get-Date).ToString('o')
  $summary.elapsedMinutes = $elapsed
  $summary.baselineOk = $baselineOk
  $summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $reports "阶段五联合窗口证据-$DqId-$Phase.json") -Encoding UTF8
  if (-not $baselineOk) { throw "窗口末基线核对未通过：$($checks | ConvertTo-Json -Compress)" }
  if ($failExits.Count -gt 0) { throw "存在失败项：$($summary.exits | ConvertTo-Json -Compress)" }
  Write-Host "=== 阶段五联合窗口全部通过 ｜ $DqId ｜ Phase=$Phase ｜ $(Get-Date -Format 'HH:mm:ss') ｜ 用时 $elapsed 分钟 ｜ 请 tester-2 立即发【释放】 ==="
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
    $summary | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $reports "阶段五联合窗口证据-$DqId-$Phase.json") -Encoding UTF8
  } catch {}
  exit 1
}
finally { Stop-All }
exit 0
