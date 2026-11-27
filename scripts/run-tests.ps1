<#
    F1–F8 自动化测试入口。

    做的事：
      1. 编译主程序（调用 scripts/build.ps1）与 tests/ 下的测试代码；
      2. 为每个功能新建一个干净的测试库 hq_test（用 docs/sql 下的建表与种子脚本），
         跑完再重建 —— 所以每个套件互不影响，也不会碰你的演示库 hospital_queue；
      3. 打印每个套件的通过/失败，最后汇总，并返回退出码（0 = 全部通过）。

    用法：
        powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1
        powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1 -Only F5
        powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1 -KeepDb

    说明：
      - 需要本机装有 mysql.exe，且能用 db.properties / 环境变量里的账号连上；
      - 测试库名固定为 hq_test，每次开始都会 DROP 重建，不要把它设成演示库。
#>
param(
    [string[]]$Only = @(),
    [switch]$KeepDb
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$dbName = 'hq_test'

# 控制台统一 UTF-8：默认 GBK(936) 的中文 Windows 下，直接跑本脚本会看到乱码
chcp 65001 > $null
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

# ---------------------------------------------------------------- mysql.exe
$mysqlExe = $env:MYSQL_EXE
if (-not $mysqlExe) {
    $candidate = Get-ChildItem 'C:\Program Files\MySQL' -Recurse -Filter 'mysql.exe' -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
    if ($candidate) { $mysqlExe = $candidate }
}
if (-not $mysqlExe) {
    $cmd = Get-Command 'mysql.exe' -ErrorAction SilentlyContinue
    if ($cmd) { $mysqlExe = $cmd.Source }
}
if (-not $mysqlExe) {
    Write-Host '[ERROR] 找不到 mysql.exe，无法创建测试库。' -ForegroundColor Red
    exit 2
}

# ---------------------------------------------------------------- db config
# 优先级：环境变量 > db.properties（本地私有）> db.properties.example（仓库模板，仅兜底）
$props = @{}
foreach ($name in @('db.properties.example', 'db.properties')) {
    $path = Join-Path $root "src\main\resources\$name"
    if (-not (Test-Path $path)) { continue }
    Get-Content $path -Encoding UTF8 |
        Where-Object { $_ -match '^\s*[^#\s][^=]*=' } |
        ForEach-Object {
            $pair = $_ -split '=', 2
            $props[$pair[0].Trim()] = $pair[1].Trim()
        }
}
$dbUrl = if ($env:HQ_DB_URL) { $env:HQ_DB_URL } elseif ($props['db.url']) { $props['db.url'] } else { '' }
$dbUser = if ($env:HQ_DB_USER) { $env:HQ_DB_USER } elseif ($props['db.user']) { $props['db.user'] } else { 'root' }
$dbPass = if ($env:HQ_DB_PASSWORD) { $env:HQ_DB_PASSWORD } elseif ($null -ne $props['db.password']) { $props['db.password'] } else { '' }
$dbHost = if ($dbUrl -match '//([^:/]+)') { $matches[1] } else { 'localhost' }
$dbPort = if ($dbUrl -match '//[^:/]+:(\d+)') { $matches[1] } else { '3306' }

if (-not $dbUrl) {
    Write-Host '[ERROR] 没有读到数据库配置：请复制 db.properties.example 为 db.properties 并填写。' -ForegroundColor Red
    exit 2
}

$env:MYSQL_PWD = $dbPass
$mysqlArgs = @("--host=$dbHost", "--port=$dbPort", "--user=$dbUser", '--default-character-set=utf8mb4')

# 先确认能连上，避免后面每个套件都报一次连接失败
& $mysqlExe @mysqlArgs -e 'SELECT 1;' 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host ("[ERROR] 连不上 MySQL（{0}:{1}，用户 {2}）：请确认服务已启动、账号密码正确。" -f $dbHost, $dbPort, $dbUser) -ForegroundColor Red
    Write-Host '        可通过环境变量 HQ_DB_USER / HQ_DB_PASSWORD / HQ_DB_URL 覆盖。' -ForegroundColor DarkGray
    exit 2
}

# ---------------------------------------------------------------- build
Write-Host '[1/3] 编译主程序 ...' -ForegroundColor Cyan
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'scripts\build.ps1') | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host '[ERROR] 主程序编译失败。' -ForegroundColor Red
    exit 2
}

$classDir = Join-Path $root 'build\classes'
$testClassDir = Join-Path $root 'build\test-classes'
if (Test-Path $testClassDir) { Remove-Item -Recurse -Force $testClassDir }
New-Item -ItemType Directory -Force -Path $testClassDir | Out-Null

$testSources = @(Get-ChildItem (Join-Path $root 'tests\java') -Recurse -Filter *.java |
    ForEach-Object { $_.FullName })
$argFile = Join-Path $root 'build\test-sources.txt'
[System.IO.File]::WriteAllLines($argFile, $testSources, [System.Text.UTF8Encoding]::new($false))

$libJars = @()
$libDir = Join-Path $root 'lib'
if (Test-Path $libDir) {
    $libJars = @(Get-ChildItem $libDir -Filter *.jar | ForEach-Object { $_.FullName })
}
$compileCp = $classDir
if ($libJars.Count -gt 0) { $compileCp = "$classDir;$($libJars -join ';')" }

Write-Host '[2/3] 编译测试代码 ...' -ForegroundColor Cyan
& javac -encoding UTF-8 -cp $compileCp -d $testClassDir "@$argFile"
if ($LASTEXITCODE -ne 0) {
    Write-Host '[ERROR] 测试代码编译失败。' -ForegroundColor Red
    exit 2
}

# ---------------------------------------------------------------- run
$suites = if ($Only.Count -gt 0) {
    # 支持 -Only F5、-Only "F3,F6"、-Only F3,F6 三种写法
    @($Only | ForEach-Object { $_ -split '[,;\s]+' } | Where-Object { $_ })
} else {
    @('F1', 'F2', 'F3', 'F4', 'F5', 'F6', 'F7', 'F8')
}
$runCp = "$classDir;$testClassDir"
if ($libJars.Count -gt 0) { $runCp = "$runCp;$($libJars -join ';')" }

$env:HQ_DB_URL = "jdbc:mysql://${dbHost}:${dbPort}/${dbName}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:HQ_DB_USER = $dbUser
$env:HQ_DB_PASSWORD = $dbPass

Write-Host '[3/3] 执行测试 ...' -ForegroundColor Cyan
$results = @()
foreach ($code in $suites) {
    # 每个套件都从种子数据重新开始，保证互不影响
    foreach ($file in @('01-schema.sql', '02-seed.sql')) {
        $text = [System.IO.File]::ReadAllText((Join-Path $root "docs\sql\$file"), [System.Text.Encoding]::UTF8)
        $text = $text -replace 'hospital_queue', $dbName
        $tmp = Join-Path $env:TEMP "hq_${dbName}_$file"
        [System.IO.File]::WriteAllText($tmp, $text, (New-Object System.Text.UTF8Encoding($false)))
        cmd /c "`"$mysqlExe`" $($mysqlArgs -join ' ') < `"$tmp`" 2>&1" | Out-Null
    }

    & java '-Dfile.encoding=UTF-8' '-Dsun.stdout.encoding=UTF-8' '-Dsun.stderr.encoding=UTF-8' `
        -cp $runCp com.lwf.hospital.test.TestRunner $code
    $exit = $LASTEXITCODE
    $results += [pscustomobject]@{ Suite = $code; Exit = $exit }
    Write-Host ''
}

if (-not $KeepDb) {
    & $mysqlExe @mysqlArgs -e "DROP DATABASE IF EXISTS $dbName;" 2>&1 | Out-Null
    Write-Host "已删除测试库 $dbName（加 -KeepDb 可保留）。" -ForegroundColor DarkGray
}

# ---------------------------------------------------------------- summary
$failed = @($results | Where-Object { $_.Exit -ne 0 })
Write-Host '==========================================' -ForegroundColor Cyan
Write-Host ("执行套件：{0}　通过：{1}　失败：{2}" -f $results.Count, ($results.Count - $failed.Count), $failed.Count)
if ($failed.Count -gt 0) {
    Write-Host ("失败套件：" + (($failed | ForEach-Object { $_.Suite }) -join '、')) -ForegroundColor Red
}
Write-Host '==========================================' -ForegroundColor Cyan

exit $(if ($failed.Count -gt 0) { 1 } else { 0 })