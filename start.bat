@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0compose\start.ps1" %*
exit /b %ERRORLEVEL%
