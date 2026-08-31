@echo off
REM ===========================================================================
REM  Bedrijfsportaal - ontwerpstudie (issue #143). Double-click this file.
REM  Starts one small local server with five listeners and opens the hub:
REM      5190 hub   5191 Werkblad   5192 Overlay   5193 Lade   5194 Vergelijker
REM  It touches nothing in the app: no build, no dev server, no engine, no network.
REM  Close this black window to stop it.
REM ===========================================================================
title LUX - bedrijfsportaal - ontwerpstudie
cd /d "%~dp0"

where node >/dev/null 2>nul
if errorlevel 1 (
  echo.
  echo   Node.js was not found on the PATH, so the pages cannot be served.
  echo   Node ships with the frontend toolchain; open a normal terminal and
  echo   check with:  node -v
  echo.
  pause
  exit /b 1
)

echo.
echo   Starting the design study on http://localhost:5190/ ...
echo   Leave this window open while you look. Close it to stop.
echo.
start "" http://localhost:5190/
node serve.mjs
pause
