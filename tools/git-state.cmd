@echo off
REM Double-click me (or run me) to see the plain-language git state. Read-only, no Claude.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0gitstate.ps1"
echo.
pause
