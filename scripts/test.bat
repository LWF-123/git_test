@echo off
rem ---------------------------------------------------------------
rem  One-click runner for automated tests (Windows)
rem
rem  Usage:
rem    scripts\test.bat          run F1-F8
rem    scripts\test.bat F5       run F5 only
rem    scripts\test.bat F3 F6    run F3 and F6 only
rem
rem  Works from any directory: it switches to the project root first.
rem ---------------------------------------------------------------
chcp 65001 >nul
setlocal
cd /d "%~dp0.."

if not exist "scripts\run-tests.ps1" (
    echo [ERROR] scripts\run-tests.ps1 not found
    pause
    exit /b 2
)

set "LIST=%*"
if not "%~1"=="" set "LIST=%LIST: =,%"

if "%~1"=="" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\run-tests.ps1"
) else (
    powershell -NoProfile -ExecutionPolicy Bypass -File "scripts\run-tests.ps1" -Only "%LIST%"
)

set "CODE=%ERRORLEVEL%"
echo.
if "%CODE%"=="0" (
    echo [OK] all tests passed
) else (
    echo [FAIL] some tests failed, exit code %CODE%
)

rem keep the window open only when launched without arguments (double-click)
if "%~1"=="" pause
exit /b %CODE%
