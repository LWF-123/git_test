@echo off
setlocal
cd /d "%~dp0"

call build.cmd
if errorlevel 1 exit /b %ERRORLEVEL%

set "JAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"

"%JAVA%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "target\classes;target\lib\*" Main
exit /b %ERRORLEVEL%
