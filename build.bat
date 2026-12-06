@echo off
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME (
    where java >nul 2>&1 || (echo Install JDK 21 and set JAVA_HOME or PATH. & exit /b 1)
)
powershell -NoProfile -ExecutionPolicy Bypass -File "gradle\prepare.ps1"
if errorlevel 1 exit /b 1
call ".build-cache\gradle-8.12.1\bin\gradle.bat" build
exit /b %errorlevel%
