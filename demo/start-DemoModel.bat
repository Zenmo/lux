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
rem  All the actual work lives in start-DemoModel.ps1, next to this file. This wrapper
rem  only picks a PowerShell, passes your options through, and keeps the window
rem  open if something goes wrong - so you can read the message.
rem
rem  Examples:
rem      start-DemoModel.bat
rem      start-DemoModel.bat -Model Demo_Woonwijk
rem      start-DemoModel.bat -NoBrowser
rem      start-DemoModel.bat -BackendPort 8090 -FrontendPort 5190
rem      start-DemoModel.bat -Stop
rem ---------------------------------------------------------------------------

set "PS=powershell.exe"
where pwsh.exe >nul 2>&1 && set "PS=pwsh.exe"

"%PS%" -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-DemoModel.ps1" %*
set "RC=%ERRORLEVEL%"

if not "%RC%"=="0" (
  echo.
  echo [start-DemoModel] Stopped with exit code %RC%. The message above says what went wrong.
  echo.
  pause
)

exit /b %RC%
