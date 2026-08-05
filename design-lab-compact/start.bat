@echo off
REM ===========================================================================
REM  design-lab-compact — double-click this file.
REM  Starts a small local server and opens the try-out page in your browser.
REM  It touches nothing in the app: no build, no dev server, no engine.
REM  Round 1 (design-lab) lives on 5180, round 2 (design-lab-choosing) on
REM  5181; this one is 5182, so all of them can be open side by side.
REM  Close this black window to stop it.
REM ===========================================================================
title LUX design lab - compact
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
echo   Starting the compact lab on http://localhost:5182/ ...
echo   Leave this window open while you look. Close it to stop.
echo.
start "" http://localhost:5182/
node serve.mjs
pause
