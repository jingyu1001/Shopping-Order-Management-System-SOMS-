# ============================================================
# SOMS 阶段一 · 联合 DQ 窗口编排（tester）
# 铁律：仅在 resource-mgr「批准 DQ-xxxx」后执行；结束由 tester 发【释放】。
# 用法：pwsh -File 阶段一_联合窗口编排.ps1 -DqId "DQ-xxxxxxxx-xxxx"
# 串行步骤：后端动态测试（schema 幂等+双启动+锚点+mvn test）→ 重启后端+前端 dev server
#           → 前端集成测试（CDP）→ 停进程 → 只读基线核对。预计 ≤13 分钟（窗口 15 分钟）。
# 协调条款：schema 复跑默认由本编排（tester）执行；若 dev-1 已在同窗口先行复跑并启动过应用，
#           用 -SkipBackendDynamic 跳过后端段（改为只读核验），避免双重 DROP。
# ============================================================
param(
  [Parameter(Mandatory = $true)][string]$DqId,
  [switch]$SkipBackendDynamic
)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8   # mysql/node 中文输出按 UTF-8 解码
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
    Start-Sleep -Milliseconds 500
  }
  return $false
}
function Sql([string]$Query) {
  $ErrorActionPreference = 'Continue'   # PS5.1：native stderr（密码警告）在 EAP=Stop 下会抛终止错误，函数作用域内放宽
  $out = & $mysql --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -N -B -e $Query 2>$null
  $code = $LASTEXITCODE
  if ($code -ne 0) { throw "mysql 查询失败：$Query" }
  return $out
}
function Stop-All {
  if ($script:vitePid)   { taskkill /PID $script:vitePid /T /F 2>$null | Out-Null; $script:vitePid = $null }
  if ($script:backendPid){ Stop-Process -Id $script:backendPid -Force -ErrorAction SilentlyContinue; $script:backendPid = $null }
  [void](Wait-Port 8080 $false 30); [void](Wait-Port 5173 $false 30)
}

try {
  Write-Host "=== 联合 DQ 窗口编排 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ==="
  foreach ($p in 8080, 5173, 9222) {
    if (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) { throw "端口 $p 被占用，窗口前置检查失败" }
  }

  # ---- 1. 后端动态测试（schema 幂等复跑 + 双启动 Runner 幂等 + 锚点 + mvn test + JaCoCo） ----
  if (-not $SkipBackendDynamic) {
    & (Join-Path $scripts '阶段一_后端动态测试.ps1') -DqId $DqId
    if ($LASTEXITCODE -ne 0) { throw "后端动态测试失败（exit=$LASTEXITCODE），中止联合窗口，详见其结果文件" }
  } else {
    Write-Host "[跳过] 后端动态段（dev-1 已复跑，按协调条款只读核验）"
  }

  # ---- 2. 重启后端（供前端代理集成项） ----
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput (Join-Path $backend 'target\app-joint-stdout.log') `
       -RedirectStandardError (Join-Path $backend 'target\app-joint-stderr.log') -PassThru -WindowStyle Hidden
  $backendPid = $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "联合窗口后端启动超时" }
  Write-Host "[OK] 后端已启动 PID=$backendPid（8080）"

  # ---- 3. 前端 dev server ----
  $v = Start-Process -FilePath "npm.cmd" -ArgumentList 'run', 'dev' -WorkingDirectory $frontend `
       -RedirectStandardOutput (Join-Path $frontend 'vite-joint-stdout.log') `
       -RedirectStandardError (Join-Path $frontend 'vite-joint-stderr.log') -PassThru -WindowStyle Hidden
  $vitePid = $v.Id
  if (-not (Wait-Port 5173 $true 60)) { throw "vite dev server 启动超时" }
  Write-Host "[OK] vite 已启动 PID=$vitePid（5173）"

  # ---- 4. 前端集成测试（Edge headless + CDP） ----
  $outJson = Join-Path $reports "阶段一前端集成测试结果-$DqId.json"
  node (Join-Path $scripts '阶段一_前端集成测试.mjs') --dq $DqId --out $outJson
  $feExit = $LASTEXITCODE
  Write-Host "[INFO] 前端集成测试 exit=$feExit，结果：$outJson"

  # ---- 5. 停进程（按 PID/进程树，禁止按名批量杀） ----
  Stop-All
  Write-Host "[OK] 进程已停，8080/5173 释放"

  # ---- 6. 只读基线核对 ----
  $counts = ((Sql "SELECT (SELECT COUNT(*) FROM soms.user), (SELECT COUNT(*) FROM soms.category), (SELECT COUNT(*) FROM soms.product), (SELECT COUNT(*) FROM soms.address), (SELECT COUNT(*) FROM soms.cart_item), (SELECT COUNT(*) FROM soms.orders), (SELECT COUNT(*) FROM soms.order_item);") -split "`t") -join ','
  $hashOk = Sql "SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '\$2a\$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';"
  $name4  = Sql "SELECT name FROM soms.product WHERE id=4;"
  $residue= Sql "SELECT (SELECT COUNT(*) FROM soms.user WHERE username LIKE 'SOMSTEST-%') + (SELECT COUNT(*) FROM soms.product WHERE name LIKE 'SOMSTEST-%');"
  Write-Host "[基线] 行数=$counts ｜ 合法哈希=$hashOk/2 ｜ id4=$name4 ｜ SOMSTEST残留=$residue"
  $baselineOk = ($counts -eq '2,4,8,1,0,0,0') -and ([int]$hashOk -eq 2) -and ($name4 -eq '简约运动水壶 750ml') -and ([int]$residue -eq 0)
  if (-not $baselineOk) { throw "基线核对未通过（CR-04 口径：id4 应为新文案）" }

  if ($feExit -ne 0) { throw "前端集成测试有失败项，开缺陷单流程（详见 JSON）" }
  Write-Host "=== 联合窗口全部通过 ｜ $DqId ｜ $(Get-Date -Format 'HH:mm:ss') ｜ 请 tester 立即发【释放】 ==="
}
catch {
  Write-Host "=== 联合窗口中止：$($_.Exception.Message) ===" -ForegroundColor Red
  Stop-All
  exit 1
}
finally { Stop-All }
exit 0
