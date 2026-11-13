podman compose --project-directory .. --file compose.yaml ^
    restart ^
    engine-dev

set "RC=%ERRORLEVEL%"

if not "%RC%"=="0" (
  echo.
  echo podman compose failed to start the services. Press enter to exit.
  pause >nul
  exit /b %RC%
)

podman compose logs --follow engine-dev
