# ============================================================
# SOMS 阶段一 · 后端动态测试脚本（tester）
# 依据：docs/test/阶段一测试计划.md v0.2 §3.1/§7、总览 §4 验收锚点
# 铁律：本脚本【只能在 resource-mgr 批准 DQ 窗口内执行】。
#       用法：pwsh -File 本脚本 -DqId "DQ-xxxxxxxx-xxxx"（批准编号必填，格式校验）
#       执行完毕由 tester 本人 send_message 发【释放】DQ-xxxx（脚本不代发）。
# 资源：后端 8080 + MySQL 写（仅 schema.sql 复跑）+ mvn test 触库。预计 ≤10 分钟。
# 数据纪律：不新增业务数据；schema 复跑后由 SeedPasswordRunner 恢复合法哈希；
#           结束按「结构+行数+合法哈希」判据核对基线（docs/test/reports/阶段一基线.md）。
# ============================================================
param(
  [Parameter(Mandatory = $true)]
  [string]$DqId
)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8   # mysql/java 中文输出按 UTF-8 解码，防 mojibake 断言误判
if ($DqId -notmatch '^DQ-\d{8}-\d{4}$') { throw "DqId 格式非法（须为 resource-mgr 批准编号，如 DQ-20261213-0003）。未获批准不得执行！" }

$ws      = "C:\Users\ASUS\Desktop\Shopping Order Management System（SOMS）"
$backend = Join-Path $ws 'backend'
$java    = "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe"   # JDK21 全路径（PATH 默认 java 是 1.8，禁用）
$mysql   = "C:\mysql\mysql-8.0.44\bin\mysql.exe"
$jar     = Join-Path $backend 'target\soms-backend-0.1.0.jar'
$schema  = Join-Path $backend 'sql\schema.sql'
$reports = Join-Path $ws 'docs\test\reports'
$results = [System.Collections.Generic.List[object]]::new()
$appPid  = $null

function Assert([bool]$Cond, [string]$Name, [string]$Detail) {
  $script:results.Add([pscustomobject]@{ Item = $Name; Pass = $Cond; Detail = $Detail })
  if ($Cond) { Write-Host "[PASS] $Name — $Detail" } else { Write-Host "[FAIL] $Name — $Detail" -ForegroundColor Red; throw "断言失败：$Name" }
}
function Sql([string]$Query) {
  $ErrorActionPreference = 'Continue'   # PS5.1：native stderr（密码警告）在 EAP=Stop 下会抛终止错误，函数作用域内放宽
  $out = & $mysql --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -N -B -e $Query 2>$null
  $code = $LASTEXITCODE
  if ($code -ne 0) { throw "mysql 查询失败（exit=$code）：$Query" }
  return $out
}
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
function Start-App([string]$Tag) {
  $stdout = Join-Path $backend "target\app-tester-$Tag-stdout.log"
  $stderr = Join-Path $backend "target\app-tester-$Tag-stderr.log"
  $p = Start-Process -FilePath $java -ArgumentList '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', "`"$jar`"" -WorkingDirectory $backend `
       -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru -WindowStyle Hidden
  $script:appPid = $p.Id
  Set-Content -Path (Join-Path $backend 'target\app-tester.pid') -Value $p.Id
  if (-not (Wait-Port 8080 $true 60)) { throw "应用 $Tag 启动超时（60s 未监听 8080），PID=$($p.Id)" }
  # 等 Runner 执行完毕：Boot 3 中端口监听/Started 日志均早于 callRunners，须等 SeedPasswordRunner 两条日志
  $deadline = (Get-Date).AddSeconds(30)
  while ((Get-Date) -lt $deadline) {
    $c = Get-Content $stdout -Raw -Encoding UTF8 -ErrorAction SilentlyContinue
    if ($c -and ([regex]::Matches($c, 'SeedPasswordRunner')).Count -ge 2) { break }
    Start-Sleep -Milliseconds 300
  }
  return $stdout
}
function Stop-App {
  if ($script:appPid) {
    Stop-Process -Id $script:appPid -Force -ErrorAction SilentlyContinue   # 按 PID，禁止按名批量杀
    $script:appPid = $null
    [void](Wait-Port 8080 $false 30)
  }
}
function Get-Counts {
  $line = Sql "SELECT (SELECT COUNT(*) FROM soms.user), (SELECT COUNT(*) FROM soms.category), (SELECT COUNT(*) FROM soms.product), (SELECT COUNT(*) FROM soms.address), (SELECT COUNT(*) FROM soms.cart_item), (SELECT COUNT(*) FROM soms.orders), (SELECT COUNT(*) FROM soms.order_item);"
  return ($line -split "`t")
}

try {
  Write-Host "=== SOMS 阶段一后端动态测试 ｜ $DqId ｜ $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') ==="

  # ---- 0. 前置检查（只读） ----
  Assert (-not (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)) 'PRE-01 8080 空闲' '无监听进程'
  Assert (Test-Path $jar) 'PRE-02 可执行 jar 存在' $jar
  $base = Get-Counts
  Assert (($base -join ',') -eq '2,4,8,1,0,0,0') 'PRE-03 基线行数' "user/category/product/address/cart/orders/order_item = $($base -join ',')"
  # JaCoCo exec 落盘目录（dev-1 提示：pom 配 ${user.home}/.soms-build；mvn test 复跑前确认/创建。
  # 纯构建数据目录，类比 .m2，免申请；2026-12-13 静态验收时已核实存在，含 dev-1 的 jacoco.exec）
  $jacocoDir = Join-Path $env:USERPROFILE '.soms-build'
  if (-not (Test-Path $jacocoDir)) { New-Item -ItemType Directory -Path $jacocoDir | Out-Null }
  Assert (Test-Path $jacocoDir) 'PRE-04 JaCoCo exec 目录就绪' $jacocoDir

  # ---- 1. SM-D02 schema.sql 幂等复跑（写库，DQ 内） ----
  # CR-04（schema v1.1）：产品 id=4 文案改「简约运动水壶 750ml」；本脚本仅断言行数/结构/哈希，不含商品名断言，无需改。
  # 联合窗口协调：architect 知会 schema 重跑可由 dev-1 执行——若 dev-1 已在同一获批窗口复跑并启动过应用，
  # 本段与 dev-1 协调后跳过重复写入（避免双重 DROP），改为只读核验后置状态；否则由 tester 按本脚本执行。
  cmd /c "`"$mysql`" --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 < `"$schema`""
  Assert ($LASTEXITCODE -eq 0) 'SM-D02a schema 复跑 exit=0' "cmd stdin 重定向执行，exit=$LASTEXITCODE"
  $c2 = Get-Counts
  Assert (($c2 -join ',') -eq '2,4,8,1,0,0,0') 'SM-D02b 复跑后行数不翻倍' "$($c2 -join ',')"
  $ph = Sql "SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '%PLACEHOLDER%' OR CHAR_LENGTH(password_hash)<>60;"
  Assert ([int]$ph -eq 2) 'SM-D02c 复跑后哈希回到占位（预期，待 Runner 重编码）' "占位/非法哈希行数=$ph"

  # ---- 2. SM-B02 首次启动 + Runner 重置（方案 b） ----
  $log1 = Start-App 'run1'
  $content1 = Get-Content $log1 -Raw -Encoding UTF8
  Assert ($content1 -match 'Started SomsApplication') 'SM-B02a 启动成功' '日志含 Started SomsApplication'
  Assert ($content1 -match '种子密码重置：用户 admin' ) 'SM-D03a Runner 重置 admin' '占位符→真实 BCrypt（影响 1 行）'
  Assert ($content1 -match '种子密码重置：用户 demo' ) 'SM-D03b Runner 重置 demo' '占位符→真实 BCrypt（影响 1 行）'

  # ---- 3. SM-B03 /api/health 契约 ----
  $h = Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/health' -UseBasicParsing
  $hJson = [System.Text.Encoding]::UTF8.GetString($h.RawContentStream.ToArray())   # PS5.1 默认 ISO-8859-1 解码会 mojibake，显式 UTF-8
  $hj = $hJson | ConvertFrom-Json
  Assert ($h.StatusCode -eq 200 -and $hj.code -eq 200 -and $hj.msg -eq '成功') 'SM-B03a health HTTP200/code200/msg成功' $hJson
  Assert ($hj.data.app -eq 'soms' -and $hj.data.status -eq 'up') 'SM-B03b health data.app/status' "app=$($hj.data.app) status=$($hj.data.status)"
  Assert ($hj.data.time -match '^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$') 'SM-B03c health time 格式' "time=$($hj.data.time)"

  # ---- 4. SM-B04 /api/db-check 契约（真实触库） ----
  $d = Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/db-check' -UseBasicParsing
  $dJson = [System.Text.Encoding]::UTF8.GetString($d.RawContentStream.ToArray())
  $dj = $dJson | ConvertFrom-Json
  Assert ($d.StatusCode -eq 200 -and $dj.code -eq 200) 'SM-B04a db-check HTTP200/code200' $dJson
  Assert ($dj.data.db -eq 'up' -and $dj.data.product -eq 'MySQL' -and $dj.data.version -eq '8.0.44') 'SM-B04b db-check data 契约' "db=$($dj.data.db) product=$($dj.data.product) version=$($dj.data.version)"
  $hashOk = Sql "SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '\$2a\$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';"
  Assert ([int]$hashOk -eq 2) 'SM-D03c 库内哈希恢复合法' "$hashOk/2 为 \$2a\$ 60 字符非占位"

  # ---- 5. Runner 幂等：二次启动应跳过重置 ----
  Stop-App
  $log2 = Start-App 'run2'
  $content2 = Get-Content $log2 -Raw -Encoding UTF8
  Assert ($content2 -match '跳过重置（幂等）') 'SM-D03d 二次启动 Runner 幂等跳过' '日志含「跳过重置（幂等）」'
  Assert ($content2 -notmatch '种子密码重置：用户') 'SM-D03e 二次启动无重置动作' '无「种子密码重置」日志'
  $d2 = Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/db-check' -UseBasicParsing
  $d2Json = [System.Text.Encoding]::UTF8.GetString($d2.RawContentStream.ToArray())
  Assert (($d2Json | ConvertFrom-Json).data.db -eq 'up') 'SM-B04c 二次启动 db-check 仍 up' $d2Json
  Stop-App

  # ---- 6. mvn test 复跑（触库，DQ 内）+ JaCoCo 重建核验 ----
  Push-Location $backend
  $testLog = Join-Path $reports 'mvn-test-tester.log'
  $ErrorActionPreference = 'Continue'   # PS5.1 下 native stderr 经 2>&1 会抛 NativeCommandError，mvn 段放宽
  mvn -B test 2>&1 | Tee-Object -FilePath $testLog | Select-Object -Last 5
  $ErrorActionPreference = 'Stop'
  $testRaw = Get-Content $testLog -Raw
  Pop-Location
  Assert ($testRaw -match 'BUILD SUCCESS') 'MVN-TEST a BUILD SUCCESS' '见 mvn-test-tester.log'
  Assert ($testRaw -match 'Tests run: 3, Failures: 0, Errors: 0, Skipped: 0') 'MVN-TEST b 3 测试全过' 'HealthControllerTest×2 + DbDownTest×1'
  $cov = Import-Csv (Join-Path $backend 'target\site\jacoco\jacoco.csv') | Where-Object { $_.CLASS -eq 'HealthController' }
  Assert ([int]$cov.INSTRUCTION_MISSED -eq 0 -and [int]$cov.INSTRUCTION_COVERED -eq 58) 'COV 核心路径 100%' "HealthController 指令 $($cov.INSTRUCTION_COVERED)/$([int]$cov.INSTRUCTION_COVERED+[int]$cov.INSTRUCTION_MISSED)，missed=$($cov.INSTRUCTION_MISSED)"

  # ---- 7. 收尾核对：基线恢复 + 无残留 + 端口释放 ----
  $c3 = Get-Counts
  Assert (($c3 -join ',') -eq '2,4,8,1,0,0,0') 'POST-01 行数恢复基线' "$($c3 -join ',')"
  $hashFinal = Sql "SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '\$2a\$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';"
  Assert ([int]$hashFinal -eq 2) 'POST-02 哈希合法（基线判据）' "$hashFinal/2"
  $residue = Sql "SELECT (SELECT COUNT(*) FROM soms.user WHERE username LIKE 'SOMSTEST-%') + (SELECT COUNT(*) FROM soms.product WHERE name LIKE 'SOMSTEST-%');"
  Assert ([int]$residue -eq 0) 'POST-03 无 SOMSTEST- 残留' "residue=$residue"
  Assert (-not (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)) 'POST-04 8080 已释放' '无监听'

  Write-Host "=== 全部通过：$($results.Count) 项 ｜ $DqId ｜ 请 tester 立即发【释放】 ==="
}
catch {
  Write-Host "=== 测试中止：$($_.Exception.Message) ===" -ForegroundColor Red
  Stop-App   # 失败也要按 PID 停进程，不占资源
  exit 1
}
finally {
  Stop-App
  $results | Format-Table -AutoSize | Out-String | Set-Content -Path (Join-Path $reports "阶段一后端动态测试结果-$DqId.md") -Encoding UTF8
}
exit 0
