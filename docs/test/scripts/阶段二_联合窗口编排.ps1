# ============================================================
# SOMS 阶段二 · 联合 DQ 窗口编排（tester）
# 铁律：仅在 resource-mgr「批准 DQ-xxxx」后执行；结束由 tester 发【释放】。
# 用法：pwsh -File 阶段二_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx"
# 串行：mvn test 55 复跑+JaCoCo≥60% 门槛 → 启动后端(新 jar) → API 黑盒测试
#       → 启动 vite → 前端 CDP 集成 → 停进程 → SQL 清理+基线断言。预算 ≤13 分钟。
# 数据纪律：SOMSTEST_ / SOMSTEST- 前缀 + 3/4 位临时标记（API 脚本内登记）；结束全清理。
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
  $out = & $mysql --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -N -B -e $Query 2>$null
  $code = $LASTEXITCODE
  if ($code -ne 0) { throw "mysql 查询失败（exit=$code）：$Query" }
  return $out
}
function Stop-All {
  if ($script:vitePid)    { taskkill /PID $script:vitePid /T /F 2>$null | Out-Null; $script:vitePid = $null }
  if ($script:backendPid) { Stop-Process -Id $script:backendPid -Force -ErrorAction SilentlyContinue; $script:backendPid = $null }
  [void](Wait-Port 8080 $false 30); [void](Wait-Port 5173 $false 30)
}
function Get-CoveragePct {
  $csv = Import-Csv (Join-Path $backend 'target\site\jacoco\jacoco.csv')
  $lm = ($csv | Measure-Object -Property LINE_MISSED -Sum).Sum
  $lc = ($csv | Measure-Object -Property LINE_COVERED -Sum).Sum
  if (($lm + $lc) -eq 0) { return 0 }
  return [math]::Round($lc / ($lm + $lc) * 100, 2)
}

try {
  Write-Host "=== 阶段二联合窗口编排 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ==="
  foreach ($p in 8080, 5173, 9222) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) { throw "端口 $p 被占用，前置检查失败" }
  }

  # ---- 1. mvn test 55 独立复跑 + JaCoCo ≥60% 硬门槛 ----
  Push-Location $backend
  $testLog = Join-Path $reports 'mvn-test-tester-s2.log'
  $ErrorActionPreference = 'Continue'
  mvn -B test 2>&1 | Tee-Object -FilePath $testLog | Select-Object -Last 4
  $ErrorActionPreference = 'Stop'
  $testRaw = Get-Content $testLog -Raw -Encoding UTF8
  Pop-Location
  if ($testRaw -notmatch 'BUILD SUCCESS') { throw "mvn test 未 BUILD SUCCESS" }
  if ($testRaw -notmatch 'Tests run: 55, Failures: 0, Errors: 0, Skipped: 0') { throw "mvn test 非 55/55 全绿（详见日志）" }
  $pct = Get-CoveragePct
  if ($pct -lt 60) {
    Write-Host "[WARN] 覆盖率 $pct% 异常偏低，按 dev-1 竞态预案单独重出报告"
    Push-Location $backend
    $ErrorActionPreference = 'Continue'
    mvn -B jacoco:report 2>&1 | Select-Object -Last 2
    $ErrorActionPreference = 'Stop'
    Pop-Location
    $pct = Get-CoveragePct
  }
  if ($pct -lt 60) { throw "JaCoCo 整体行覆盖 $pct% < 60% 硬指标" }
  Write-Host "[OK] mvn test 55/55 ｜ JaCoCo 行覆盖 $pct% ≥60%"

  # ---- 2. 启动后端（dev-1 DQ-0009 重打包的新 jar） ----
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput (Join-Path $backend 'target\app-s2-joint-stdout.log') `
       -RedirectStandardError (Join-Path $backend 'target\app-s2-joint-stderr.log') -PassThru -WindowStyle Hidden
  $backendPid = $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "后端启动超时" }
  Start-Sleep -Seconds 3   # Runner 幂等跳过 settles
  Write-Host "[OK] 后端 PID=$backendPid（8080）"

  # ---- 3. 后端 API 黑盒测试 ----
  node (Join-Path $scripts '阶段二_后端API测试.mjs') --dq $DqId --out (Join-Path $reports "阶段二后端API测试结果-$DqId.json")
  $apiExit = $LASTEXITCODE
  Write-Host "[INFO] API 测试 exit=$apiExit"

  # ---- 4. 前端 dev server + CDP 集成 ----
  $v = Start-Process -FilePath "npm.cmd" -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
       -RedirectStandardOutput (Join-Path $frontend 'vite-s2-joint-stdout.log') `
       -RedirectStandardError (Join-Path $frontend 'vite-s2-joint-stderr.log') -PassThru -WindowStyle Hidden
  $vitePid = $v.Id
  if (-not (Wait-Port 5173 $true 60)) { throw "vite 启动超时" }
  node (Join-Path $scripts '阶段二_前端集成测试.mjs') --dq $DqId --out (Join-Path $reports "阶段二前端集成测试结果-$DqId.json")
  $feExit = $LASTEXITCODE
  Write-Host "[INFO] 前端集成 exit=$feExit"

  # ---- 5. 停进程 ----
  Stop-All
  Write-Host "[OK] 进程已停，8080/5173 释放"

  # ---- 6. SQL 兜底清理（CDP 测试用户等）+ 基线断言 ----
  Sql "DELETE FROM soms.cart_item WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST%');" | Out-Null
  Sql "DELETE FROM soms.address WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST%');" | Out-Null
  Sql "DELETE FROM soms.user WHERE username LIKE 'SOMSTEST%';" | Out-Null
  Sql "DELETE FROM soms.product WHERE name LIKE 'SOMSTEST%';" | Out-Null
  Sql "DELETE FROM soms.category WHERE name LIKE 'SOMSTEST%';" | Out-Null
  $counts = ((Sql "SELECT (SELECT COUNT(*) FROM soms.user),(SELECT COUNT(*) FROM soms.category),(SELECT COUNT(*) FROM soms.product),(SELECT COUNT(*) FROM soms.address),(SELECT COUNT(*) FROM soms.cart_item),(SELECT COUNT(*) FROM soms.orders),(SELECT COUNT(*) FROM soms.order_item);") -split "`t") -join ','
  $hash = Sql "SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '\$2a\$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';"
  $name4 = Sql "SELECT name FROM soms.product WHERE id=4;"
  $residue = Sql "SELECT (SELECT COUNT(*) FROM soms.user WHERE username LIKE 'SOMSTEST%' OR username LIKE 'T3%' OR username LIKE 'T4%')+(SELECT COUNT(*) FROM soms.product WHERE name LIKE 'SOMSTEST%')+(SELECT COUNT(*) FROM soms.category WHERE name LIKE 'SOMSTEST%');"
  Write-Host "[基线] counts=$counts ｜ hash=$hash/2 ｜ id4=$name4 ｜ residue=$residue"
  $baselineOk = ($counts -eq '2,4,8,1,0,0,0') -and ([int]$hash -eq 2) -and ($name4 -eq '简约运动水壶 750ml') -and ([int]$residue -eq 0)
  if (-not $baselineOk) { throw "基线核对未通过" }

  if ($apiExit -ne 0 -or $feExit -ne 0) { throw "存在失败项（API exit=$apiExit / FE exit=$feExit），走缺陷单流程，详见结果 JSON" }
  Write-Host "=== 阶段二联合窗口全部通过 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ｜ 请 tester 立即发【释放】 ==="
}
catch {
  Write-Host "=== 联合窗口中止：$($_.Exception.Message) ===" -ForegroundColor Red
  Stop-All
  # 失败也兜底清理，不留测试数据
  try {
    $ErrorActionPreference = 'Continue'
    Sql "DELETE FROM soms.cart_item WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST%');" | Out-Null
    Sql "DELETE FROM soms.address WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST%');" | Out-Null
    Sql "DELETE FROM soms.user WHERE username LIKE 'SOMSTEST%';" | Out-Null
    Sql "DELETE FROM soms.product WHERE name LIKE 'SOMSTEST%';" | Out-Null
    Sql "DELETE FROM soms.category WHERE name LIKE 'SOMSTEST%';" | Out-Null
  } catch {}
  exit 1
}
finally { Stop-All }
exit 0
