@echo off
setlocal
cd /d "%~dp0"

call build.cmd
if errorlevel 1 exit /b %ERRORLEVEL%

set "JAVAC=javac"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC=%JAVA_HOME%\bin\javac.exe"
set "JAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"

if not exist "target\demo-classes" mkdir "target\demo-classes"
"%JAVAC%" -encoding UTF-8 --release 17 -cp "target\classes" -d "target\demo-classes" "test\TestDataStore.java"
if errorlevel 1 exit /b 1

"%JAVA%" -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Dhospital.datastore=TestDataStore -cp "target\classes;target\demo-classes" Main
exit /b %ERRORLEVEL%
