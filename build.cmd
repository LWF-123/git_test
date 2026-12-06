@echo off
setlocal
set "MVN="

where mvn.cmd >nul 2>nul && set "MVN=mvn.cmd"

if not defined MVN if defined MAVEN_HOME if exist "%MAVEN_HOME%\bin\mvn.cmd" set "MVN=%MAVEN_HOME%\bin\mvn.cmd"
if not defined MVN if defined IDEA_HOME if exist "%IDEA_HOME%\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%IDEA_HOME%\plugins\maven\lib\maven3\bin\mvn.cmd"

for /d %%D in ("D:\IntelliJ IDEA*") do (
    if not defined MVN if exist "%%~fD\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%%~fD\plugins\maven\lib\maven3\bin\mvn.cmd"
)
for /d %%D in ("C:\Program Files\JetBrains\IntelliJ IDEA*") do (
    if not defined MVN if exist "%%~fD\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%%~fD\plugins\maven\lib\maven3\bin\mvn.cmd"
)

if not defined MVN (
    echo Maven not found.
    echo Use the Maven tool window in IDEA, or install Maven and add its bin directory to PATH.
    exit /b 1
)

echo Using Maven: %MVN%
if /I "%~1"=="clean" (
    call "%MVN%" clean compile
) else (
    call "%MVN%" compile
)
exit /b %ERRORLEVEL%
