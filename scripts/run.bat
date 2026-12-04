@echo off
rem ---------------------------------------------------------------
rem  Hospital queue system - one click launcher (Windows)
rem  Double click this file, or run: scripts\run.bat
rem ---------------------------------------------------------------
chcp 65001 >nul
setlocal enabledelayedexpansion
cd /d "%~dp0.."

if not exist "lib\mysql-connector-j-*.jar" (
    if not exist "lib\*.jar" (
        echo [WARN] No JDBC driver found in lib\ - the app will start but cannot reach MySQL.
    )
)

if not exist "build\classes\com\lwf\hospital\Main.class" (
    echo [BUILD] Compiling ...
    powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\build.ps1"
    if errorlevel 1 (
        echo [ERROR] Build failed.
        pause
        exit /b 1
    )
)

echo [DATE] Refreshing stale schedule dates ...
powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\refresh-dates.ps1"

set "CP=build\classes"
for %%f in ("lib\*.jar") do set "CP=!CP!;%%~ff"

echo [RUN] java -cp "%CP%" com.lwf.hospital.Main
java -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dsun.stderr.encoding=UTF-8 -cp "%CP%" com.lwf.hospital.Main

echo.
pause
endlocal