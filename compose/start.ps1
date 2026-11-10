# Change working dir to script dir
Set-Location $PSScriptRoot

# Start Podman machine if it isn't running already (required on Windows and macOS, not Linux)
if (-not $IsLinux) {
    $machineState = podman machine inspect --format "{{.State}}" 2>$null
    if ($LASTEXITCODE -ne 0 -or $machineState -ne "running") {
        Write-Host "Starting Podman machine..."
        podman machine start
        if ($LASTEXITCODE -ne 0) {
            Write-Host ""
            Write-Host "podman machine failed to start. Press enter to exit."
            $null = Read-Host
            exit $LASTEXITCODE
        }
    }
}

podman compose --file compose.yaml `
    up --wait --build --force-recreate `
    engine-dev ui-dev

$rc = $LASTEXITCODE
if ($rc -ne 0) {
    Write-Host ""
    Write-Host "podman compose failed to start the services. Press enter to exit."
    $null = Read-Host
    exit $rc
}

# The UI is published on LUX_FRONTEND_PORT from .env, next to this script.
$uiHostPort = "5175"
$varsFile = Join-Path $PSScriptRoot ".env"
if (Test-Path $varsFile) {
    foreach ($line in Get-Content $varsFile) {
        if ($line -match '^\s*LUX_FRONTEND_PORT\s*=\s*(.+?)\s*$') {
            $uiHostPort = $matches[1]
        }
    }
}

Start-Process "http://localhost:$uiHostPort"

podman compose logs --follow engine-dev ui-dev
