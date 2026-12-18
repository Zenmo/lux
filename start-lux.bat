@echo off
setlocal
rem ---------------------------------------------------------------------------
rem  LUX energy twin - one-command start (issue #6).
rem
rem  Double-click this file, or run it from a terminal. It starts the Java
rem  engine and the web UI, each in its own window, and opens your browser as
rem  soon as both of them really answer.
rem
rem  It starts all three demo datasets, unless -Model names one of them:
rem  Demo_Bedrijventerrein, Demo_Woonwijk or Demo_Regio.
rem
rem  All the actual work lives in start-lux.ps1, next to this file. This wrapper
rem  only picks a PowerShell, passes your options through, and keeps the window
rem  open if something goes wrong - so you can read the message.
rem
rem  Examples:
rem      start-lux.bat
rem      start-lux.bat -Model Demo_Woonwijk
rem      start-lux.bat -NoBrowser
rem      start-lux.bat -BackendPort 8090 -FrontendPort 5190
rem      start-lux.bat -Stop
rem ---------------------------------------------------------------------------

set "PS=powershell.exe"
where pwsh.exe >nul 2>&1 && set "PS=pwsh.exe"

"%PS%" -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-lux.ps1" %*
set "RC=%ERRORLEVEL%"

if not "%RC%"=="0" (
  echo.
  echo [start-lux] Stopped with exit code %RC%. The message above says what went wrong.
  echo.
  pause
)

exit /b %RC%
