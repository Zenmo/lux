@echo off
setlocal

call "%~dp0demo\backend\gradlew.bat" -p "%~dp0demo\backend" runDataAssemblerRegionModel
set "RC=%ERRORLEVEL%"

echo.
if "%RC%"=="0" (
  echo [run-DataAssembler-RegionModel] Done.
) else (
  echo [run-DataAssembler-RegionModel] Stopped with exit code %RC%. The message above says what went wrong.
)
echo.
pause

exit /b %RC%
