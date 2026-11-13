podman compose --file compose.yaml up --wait --force-recreate --build demo-prod
set "RC=%ERRORLEVEL%"

if not "%RC%"=="0" (
  echo.
  echo podman compose failed to start the service. The message above says what went wrong.
  echo press enter to exit
  pause >nul
  exit /b %RC%
)

start "" http://localhost:8080

podman compose logs --follow demo-prod
