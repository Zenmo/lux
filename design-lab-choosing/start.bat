@echo off
REM ===========================================================================
REM  design-lab-choosing — double-click this file.
REM  Starts a small local server and opens the try-out page in your browser.
REM  It touches nothing in the app: no build, no dev server, no engine.
REM  Round 1 (design-lab) lives on port 5180; this one is 5181, so both can
REM  be open side by side.
REM  Close this black window to stop it.
REM ===========================================================================
title LUX design lab - choosing
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo.
  echo   Node.js was not found on the PATH, so the page cannot be served.
  echo   Node ships with the frontend toolchain; open a normal terminal and
  echo   check with:  node -v
  echo.
  pause
  exit /b 1
)

echo.
echo   Starting the choosing lab on http://localhost:5181/ ...
echo   Leave this window open while you look. Close it to stop.
echo.
start "" http://localhost:5181/
node serve.mjs
pause
