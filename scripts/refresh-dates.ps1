<#
    Refresh stale doctor schedules before a demo / test run.

    What it does:
        - Finds every schedule whose work_date is before today.
        - Moves them forward to today (or later, keeping the original day offsets).
        - If the target (doctor, date, period) slot is taken, the row is pushed
          to the next free day (up to 14 days ahead), so the unique key never breaks.
        - Does nothing when there is no stale row (safe to run every time).

    Config resolution (same order as the app):
        env HQ_DB_URL / HQ_DB_USER / HQ_DB_PASSWORD
        > src/main/resources/db.properties
        > built-in defaults (localhost:3306/hospital_queue, root/123456)

    Usage:
        powershell -NoProfile -ExecutionPolicy Bypass -File scripts/refresh-dates.ps1
#>

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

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
    Write-Host '[DATE] 未找到 mysql.exe，跳过排班日期刷新（不影响程序启动）。'
    exit 0
}

# ---------------------------------------------------------------- db config
$props = @{}
$propFile = Join-Path $root 'src\main\resources\db.properties'
if (Test-Path $propFile) {
    Get-Content $propFile -Encoding UTF8 |
        Where-Object { $_ -match '^\s*[^#\s][^=]*=' } |
        ForEach-Object {
            $pair = $_ -split '=', 2
            $props[$pair[0].Trim()] = $pair[1].Trim()
        }
}

$dbUrl = if ($env:HQ_DB_URL) { $env:HQ_DB_URL } elseif ($props['db.url']) { $props['db.url'] } else { '' }
$dbUser = if ($env:HQ_DB_USER) { $env:HQ_DB_USER } elseif ($props['db.user']) { $props['db.user'] } else { 'root' }
$dbPass = if ($env:HQ_DB_PASSWORD) { $env:HQ_DB_PASSWORD } elseif ($null -ne $props['db.password']) { $props['db.password'] } else { '123456' }

$dbHost = if ($dbUrl -match '//([^:/]+)') { $matches[1] } else { 'localhost' }
$dbPort = if ($dbUrl -match '//[^:/]+:(\d+)') { $matches[1] } else { '3306' }
$dbName = if ($dbUrl -match '/([A-Za-z0-9_]+)(\?|$)') { $matches[1] } else { 'hospital_queue' }

$env:MYSQL_PWD = $dbPass

function Invoke-Sql([string]$sql) {
    & $mysqlExe "--host=$dbHost" "--port=$dbPort" "--user=$dbUser" `
        '--default-character-set=utf8mb4' '-N' '-B' "--database=$dbName" '-e' $sql
}

function Try-Ping {
    & $mysqlExe "--host=$dbHost" "--port=$dbPort" "--user=$dbUser" `
        '--default-character-set=utf8mb4' '-N' '-B' "-e" 'SELECT 1;' 2>$null | Out-Null
    return $LASTEXITCODE -eq 0
}

if (-not (Try-Ping)) {
    Write-Host '[DATE] 连不上 MySQL，跳过排班日期刷新（不影响程序启动）。'
    exit 0
}

# ---------------------------------------------------------------- refresh
$stale = Invoke-Sql 'SELECT id, doctor_id, work_date, period FROM doctor_schedule WHERE work_date < CURDATE() ORDER BY work_date, id;'
if (-not $stale) {
    Write-Host '[DATE] 排班日期都是今天及以后，无需刷新。'
    exit 0
}

$today = (Get-Date).Date
$rows = foreach ($line in $stale) {
    $parts = $line -split "`t"
    [pscustomobject]@{
        Id       = [int]$parts[0]
        DoctorId = $parts[1]
        Date     = [datetime]::ParseExact($parts[2], 'yyyy-MM-dd', $null)
        Period   = $parts[3]
    }
}

$minDate = ($rows | Measure-Object -Property Date -Minimum).Minimum
$moved = 0
$skipped = 0

foreach ($row in $rows) {
    $offset = [int](($row.Date - $minDate).TotalDays)

    $target = $null
    for ($i = 0; $i -lt 14; $i++) {
        $candidate = $today.AddDays($offset + $i).ToString('yyyy-MM-dd')
        $conflict = Invoke-Sql ("SELECT COUNT(*) FROM doctor_schedule WHERE doctor_id={0} AND work_date='{1}' AND period='{2}' AND id<>{3};" -f $row.DoctorId, $candidate, $row.Period, $row.Id)
        if ([int]$conflict -eq 0) {
            $target = $candidate
            break
        }
    }

    if (-not $target) {
        Write-Host ("[DATE] 排班 {0}（医生 {1}）14 天内找不到空位，已跳过。" -f $row.Id, $row.DoctorId)
        $skipped++
        continue
    }

    Invoke-Sql ("UPDATE doctor_schedule SET work_date='{0}' WHERE id={1};" -f $target, $row.Id) | Out-Null
    Write-Host ("[DATE] 排班 {0}：{1} -> {2}" -f $row.Id, $row.Date.ToString('yyyy-MM-dd'), $target)
    $moved++
}

$summary = "[DATE] 已刷新过期排班 {0} 条" -f $moved
if ($skipped -gt 0) { $summary += "，跳过 $skipped 条" }
Write-Host ($summary + '。')
exit 0