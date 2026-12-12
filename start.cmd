@echo off
setlocal
title LogariasmosOCR
cd /d "%~dp0" || exit /b 1

rem Prefer the optional portable tools from the Windows setup guide.
set "TOOLS=%LOCALAPPDATA%\LogariasmosTools"
if exist "%TOOLS%\jdk-21.0.13.1+2\bin\javac.exe" set "JAVA_HOME=%TOOLS%\jdk-21.0.13.1+2"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
set "PATH=%TOOLS%\apache-maven-3.9.11\bin;%TOOLS%\node-v24.19.0-win-x64;%PATH%"
where node.exe >nul 2>&1 || goto missing
node.exe scripts\start.mjs
if errorlevel 1 goto failed
exit /b 0

:missing
echo Node.js is missing. Follow the Windows setup in README.md.
:failed
pause
exit /b 1
