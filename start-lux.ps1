<#
.SYNOPSIS
    Starts LUX locally: the Java engine and the web UI, each in its own window, and opens the
    browser once BOTH of them actually answer.

.DESCRIPTION
    This is the script behind start-lux.bat. Run the .bat (double-click is fine) unless you want
    to pass options.

    The engine serves all three demo datasets, switched between in the web UI, unless -Model names
    one of them: Demo_Bedrijventerrein, Demo_Woonwijk or Demo_Regio. The web UI then shows only that one.

    What it does, in order:
      1. checks the prerequisites (Java, Node, npm, the project files, the two ports),
      2. compiles the backend AND the shared Kotlin/JS library -- always, and stops on a compile
         error instead of running old classes (running a stale build is the one failure mode that
         silently lies to you),
      3. starts the engine in its own window       (demo\backend\gradlew.bat runCatalogServer, or
         runDemo_Woonwijk and so on for one dataset),
      4. starts the web UI in its own window       (npm run dev in demo\frontend), installing the
         workspace packages first if node_modules is missing,
      5. waits until both really answer, then opens the browser,
      6. stops both cleanly on Ctrl-C or when this window closes.

    WHERE THE TWO HALVES LIVE. The engine's entry points (RunCatalogServer for all datasets, and a Run
    class per dataset) and their tasks are declared in demo\backend -- a SEPARATE Gradle build that
    pulls backend\ in as a composite.
    The runnable web app is demo\frontend; the repo-root frontend\ is the component library it consumes
    and has no dev server of its own. Both were wrong here until 20 August 2026, which made this script
    fail on the very first Gradle call.

.PARAMETER BackendPort
    Port for the engine's JSON API. Default 8080, or the LUX_BACKEND_PORT environment variable.

.PARAMETER FrontendPort
    Port for the web UI. Default 5175, or the LUX_FRONTEND_PORT environment variable.

.PARAMETER Model
    The demo dataset to start; the web UI then shows only this one: Demo_Bedrijventerrein,
    Demo_Woonwijk or Demo_Regio. Default All: every dataset in one engine, switched between in the UI.

.PARAMETER TimeoutSeconds
    How long to wait for the two servers before giving up. Default 300.

.PARAMETER NoBrowser
    Start everything but do not open a browser window.

.PARAMETER Stop
    Do not start anything: stop LUX servers that are still running on those ports, and exit.

.EXAMPLE
    .\start-lux.bat

.EXAMPLE
    .\start-lux.bat -Model Demo_Woonwijk

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\start-lux.ps1 -BackendPort 8090 -FrontendPort 5190

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\start-lux.ps1 -Stop
#>
[CmdletBinding()]
param(
    [int]    $BackendPort    = 0,
    [int]    $FrontendPort   = 0,
    [ValidateSet('All', 'Demo_Bedrijventerrein', 'Demo_Woonwijk', 'Demo_Regio', IgnoreCase = $false)]
    [string] $Model          = 'All',
    [int]    $TimeoutSeconds = 300,
    [switch] $NoBrowser,
    [switch] $Stop
)

# 'Continue', deliberately: Gradle, npm and Vite all write ordinary progress lines to stderr, and
# under 'Stop' PowerShell would abort the start on a harmless warning. Every step below checks its
# own exit code instead, which is the thing that actually says pass or fail.
$ErrorActionPreference = 'Continue'
$startedAt = Get-Date

$repoRoot    = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir  = Join-Path $repoRoot 'backend'
$demoBackend = Join-Path $repoRoot 'demo\backend'    # the composite build that declares runCatalogServer
$frontendDir = Join-Path $repoRoot 'demo\frontend'   # the runnable app; repo-root frontend\ is its library
$gradlew     = Join-Path $backendDir 'gradlew.bat'
$demoGradlew = Join-Path $demoBackend 'gradlew.bat'

if ($BackendPort -le 0) {
    if ($env:LUX_BACKEND_PORT) { $BackendPort = [int]$env:LUX_BACKEND_PORT } else { $BackendPort = 8080 }
}
if ($FrontendPort -le 0) {
    if ($env:LUX_FRONTEND_PORT) { $FrontendPort = [int]$env:LUX_FRONTEND_PORT } else { $FrontendPort = 5175 }
}

# ----------------------------------------------------------------------------- small helpers

function Write-Step ([string]$Text) { Write-Host ""; Write-Host $Text -ForegroundColor Cyan }
function Write-Ok   ([string]$Text) { Write-Host "  [ok]   $Text" -ForegroundColor Green }
function Write-Bad  ([string]$Text) { Write-Host "  [FAIL] $Text" -ForegroundColor Red }
function Write-Info ([string]$Text) { Write-Host "         $Text" -ForegroundColor DarkGray }

function Elapsed { [math]::Round(((Get-Date) - $startedAt).TotalSeconds, 1) }

# Which process ids are LISTENING on a port (empty array = the port is free).
function Get-PortOwners ([int]$Port) {
    $owners = @()
    if (Get-Command Get-NetTCPConnection -ErrorAction SilentlyContinue) {
        $conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
        foreach ($c in $conns) { $owners += [int]$c.OwningProcess }
    } else {
        foreach ($line in (cmd /c "netstat -ano -p tcp")) {
            if ($line -match "^\s*TCP\s+\S+:$Port\s+\S+\s+LISTENING\s+(\d+)\s*$") { $owners += [int]$matches[1] }
        }
    }
    return @($owners | Sort-Object -Unique)
}

function Get-ProcessLabel ([int]$ProcessId) {
    $p = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
    if (-not $p) { return "pid $ProcessId" }
    return "$($p.ProcessName).exe (pid $ProcessId)"
}

function Get-ProcessCommandLine ([int]$ProcessId) {
    try {
        $w = Get-CimInstance Win32_Process -Filter "ProcessId = $ProcessId" -ErrorAction Stop
        return "$($w.CommandLine)"
    } catch { return "" }
}

# A LUX server is one we can attribute: the engine's main class, or a vite dev server. Anything
# else on the port is left alone -- we never kill a process we cannot name.
#
# Gradle's wrapper and daemon are deliberately NOT matched here. Neither of them ever listens on
# our ports, so they could only be hit by accident, and killing a daemon throws away the warm
# build state that makes the next start fast: a cold daemon recompiles from scratch.
function Test-IsLuxProcess ([int]$ProcessId) {
    $cmdLine = Get-ProcessCommandLine $ProcessId
    if (-not $cmdLine) { return $false }
    return ($cmdLine -match 'RunCatalogServer|energy\.lux|[\\/]vite[\\/]|vite\.js')
}

function Stop-Tree ([int]$ProcessId) {
    & cmd /c "taskkill /PID $ProcessId /T /F >nul 2>&1"
}

# Stops what we started: first the two windows (whole process tree), then anything still
# listening on our ports that we can positively attribute to LUX.
function Stop-Lux ([int[]]$WindowPids, [int[]]$Ports, [switch]$Quiet) {
    foreach ($procId in $WindowPids) {
        if ($procId -gt 0) { Stop-Tree $procId }
    }
    foreach ($port in $Ports) {
        foreach ($procId in (Get-PortOwners $port)) {
            if (Test-IsLuxProcess $procId) {
                if (-not $Quiet) { Write-Info "stopping $(Get-ProcessLabel $procId) on port $port" }
                Stop-Tree $procId
            } elseif (-not $Quiet) {
                Write-Info "left alone: $(Get-ProcessLabel $procId) on port $port is not a LUX server"
            }
        }
    }
}

# One HTTP probe. True only on a real answer.
function Test-Answers ([string]$Url, [int]$TimeoutSec = 5) {
    try {
        $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec $TimeoutSec
        return ([int]$r.StatusCode -ge 200 -and [int]$r.StatusCode -lt 400)
    } catch {
        return $false
    }
}

# ----------------------------------------------------------------------------- -Stop mode

if ($Stop) {
    Write-Host "Stopping LUX servers on ports $BackendPort and $FrontendPort ..." -ForegroundColor Cyan
    Stop-Lux -WindowPids @() -Ports @($BackendPort, $FrontendPort)
    Start-Sleep -Seconds 1
    $left = @(Get-PortOwners $BackendPort) + @(Get-PortOwners $FrontendPort)
    if ($left.Count -eq 0) {
        Write-Ok "both ports are free again"
    } else {
        $who = ($left | ForEach-Object { Get-ProcessLabel $_ }) -join ', '
        Write-Info "still in use by $who - not a LUX server, so it was left alone"
    }
    exit 0
}

# ----------------------------------------------------------------------------- 1. prerequisites

Write-Host ""
Write-Host "LUX energy twin - one-command start" -ForegroundColor White
Write-Host "dataset $Model  |  engine on http://localhost:$BackendPort  |  web UI on http://localhost:$FrontendPort" -ForegroundColor DarkGray

Write-Step "1/5  Checking prerequisites"

$checksRun = 0
$problems  = @()

function Add-Problem ([string]$What, [string]$HowToFix) {
    Write-Bad $What
    Write-Host "         $HowToFix" -ForegroundColor Yellow
    $script:problems += $What
}

# (1) Java on PATH
$checksRun++
$javaCmd = Get-Command java -ErrorAction SilentlyContinue
if (-not $javaCmd) {
    Add-Problem "Java is not installed, or not on your PATH." `
        "Install it, then open a NEW terminal:  winget install Microsoft.OpenJDK.25"
} else {
    Write-Ok "Java found: $($javaCmd.Source)"
}

# (2) Java version >= 17 (Gradle's own requirement; Gradle downloads the JDK the build needs)
$checksRun++
if ($javaCmd) {
    # java prints its version on stderr, so ask cmd to merge the streams for us.
    $javaVersionText = (& cmd /c "java -version 2>&1" | Select-Object -First 1)
    $javaMajor = 0
    if ($javaVersionText -match 'version "(\d+)(?:\.(\d+))?') {
        $javaMajor = [int]$matches[1]
        if ($javaMajor -eq 1 -and $matches[2]) { $javaMajor = [int]$matches[2] }
    }
    if ($javaMajor -ge 17) {
        Write-Ok "Java version $javaMajor (17 or higher is required)"
    } else {
        Add-Problem "Java is version $javaMajor; LUX needs 17 or higher. ($javaVersionText)" `
            "Install a newer one:  winget install Microsoft.OpenJDK.25   then open a NEW terminal."
    }
} else {
    Write-Info "skipped the Java version check - no Java to ask"
}

# (3) Node on PATH
$checksRun++
$nodeCmd = Get-Command node -ErrorAction SilentlyContinue
if (-not $nodeCmd) {
    Add-Problem "Node.js is not installed, or not on your PATH." `
        "Install it, then open a NEW terminal:  winget install OpenJS.NodeJS.LTS"
} else {
    Write-Ok "Node found: $($nodeCmd.Source)"
}

# (4) Node version >= 20 (the version the web UI's build tool needs)
$checksRun++
if ($nodeCmd) {
    $nodeVersionText = (& node --version) 2>$null
    $nodeMajor = 0
    if ("$nodeVersionText" -match 'v?(\d+)\.') { $nodeMajor = [int]$matches[1] }
    if ($nodeMajor -ge 20) {
        Write-Ok "Node version $nodeVersionText (20 or higher is required)"
    } else {
        Add-Problem "Node.js is $nodeVersionText; the web UI needs version 20 or higher." `
            "Install a newer one:  winget install OpenJS.NodeJS.LTS   then open a NEW terminal."
    }
} else {
    Write-Info "skipped the Node version check - no Node to ask"
}

# (5) npm on PATH
$checksRun++
$npmCmd = Get-Command npm -ErrorAction SilentlyContinue
if (-not $npmCmd) {
    Add-Problem "npm was not found (it normally comes with Node.js)." `
        "Reinstall Node.js from https://nodejs.org and open a NEW terminal."
} else {
    Write-Ok "npm found: $($npmCmd.Source)"
}

# (6) both build wrappers are where we expect them: backend\ builds the shared JS library, demo\backend
#     builds and runs the engine.
$checksRun++
if ((Test-Path $gradlew) -and (Test-Path $demoGradlew)) {
    Write-Ok "build scripts found: backend\gradlew.bat and demo\backend\gradlew.bat"
} else {
    $missing = @()
    if (-not (Test-Path $gradlew)) { $missing += 'backend\gradlew.bat' }
    if (-not (Test-Path $demoGradlew)) { $missing += 'demo\backend\gradlew.bat' }
    Add-Problem "$($missing -join ' and ') is missing - this script is not sitting in the LUX repository." `
        "Put start-lux.bat back in the folder that contains 'backend' and 'demo', and run it there."
}

# (7) the runnable web app is where we expect it
$checksRun++
if (Test-Path (Join-Path $frontendDir 'package.json')) {
    Write-Ok "web UI project found: demo\frontend\package.json"
} else {
    Add-Problem "demo\frontend\package.json is missing - this script is not sitting in the LUX repository." `
        "Put start-lux.bat back in the folder that contains 'backend' and 'demo', and run it there."
}

# (8) engine port free
$checksRun++
$backendOwners = Get-PortOwners $BackendPort
if ($backendOwners.Count -eq 0) {
    Write-Ok "port $BackendPort (engine) is free"
} else {
    $who = ($backendOwners | ForEach-Object { Get-ProcessLabel $_ }) -join ', '
    Add-Problem "port $BackendPort is already in use by $who." `
        "Stop it, or run:  start-lux.bat -Stop     or pick another port:  set LUX_BACKEND_PORT=8090"
}

# (9) web UI port free
$checksRun++
$frontendOwners = Get-PortOwners $FrontendPort
if ($frontendOwners.Count -eq 0) {
    Write-Ok "port $FrontendPort (web UI) is free"
} else {
    $who = ($frontendOwners | ForEach-Object { Get-ProcessLabel $_ }) -join ', '
    Add-Problem "port $FrontendPort is already in use by $who." `
        "Stop it, or run:  start-lux.bat -Stop     or pick another port:  set LUX_FRONTEND_PORT=5190"
}

if ($problems.Count -gt 0) {
    Write-Host ""
    Write-Host "$($problems.Count) of $checksRun checks failed - nothing was started." -ForegroundColor Red
    Write-Host "Fix the point(s) above and run start-lux.bat again." -ForegroundColor Red
    exit 1
}
Write-Info "$checksRun of $checksRun checks passed."

# ----------------------------------------------------------------------------- 2. compile the engine

# ALWAYS compile, never skip: a start script that quietly runs yesterday's classes is worse than
# one that fails, because the app looks fine and the numbers are old.
Write-Step "2/5  Compiling the engine and the shared library (always - so you never run an old build)"
Write-Info "demo\backend\gradlew.bat classes   (first run downloads Gradle + the JDK it needs)"

$compileStart = Get-Date
Push-Location $demoBackend
try {
    & $demoGradlew 'classes'
    $compileExit = $LASTEXITCODE
} finally {
    Pop-Location
}

# The web UI imports `lux-shared` as a file: dependency on this Gradle output, so npm install below cannot
# even RESOLVE the workspace until it exists -- and a stale one fails at runtime with a missing export
# rather than at build time. Same rule as the engine: rebuild it every start, never trust yesterday's.
if ($compileExit -eq 0) {
    Write-Info "backend\gradlew.bat :shared:jsBrowserProductionLibraryDistribution   (the UI's lux-shared package)"
    Push-Location $backendDir
    try {
        & $gradlew ':shared:jsBrowserProductionLibraryDistribution'
        $compileExit = $LASTEXITCODE
    } finally {
        Pop-Location
    }
}
$compileSeconds = [math]::Round(((Get-Date) - $compileStart).TotalSeconds, 1)

if ($compileExit -ne 0) {
    Write-Host ""
    Write-Bad "The build failed (Gradle exit code $compileExit)."
    Write-Host "         The compiler errors are printed above, in red, with file and line number." -ForegroundColor Yellow
    Write-Host "         Nothing was started: LUX will not run an old build behind your back." -ForegroundColor Yellow
    exit 1
}
Write-Ok "engine and shared library compiled in $compileSeconds s"

# ----------------------------------------------------------------------------- 3. start the engine

Write-Step "3/5  Starting the engine in its own window"

# Every demo dataset has its own Gradle task: runDemo_Bedrijventerrein, runDemo_Woonwijk or runDemo_Regio.
# All: every dataset in one engine, which opens on the business park.
if ($Model -eq 'All') {
    $engineTask = 'runCatalogServer'
    $firstDataset = 'Demo_Bedrijventerrein'
} else {
    $engineTask = 'run' + $Model
    $firstDataset = $Model
}
$backendCommand = '/c title LUX engine - port ' + $BackendPort +
                  ' & call "' + $demoGradlew + '" ' + $engineTask + ' --args=' + $BackendPort +
                  ' & echo. & echo [LUX engine] this window has stopped - the message above says why. & pause'
$backendWindow = Start-Process -FilePath 'cmd.exe' -ArgumentList $backendCommand `
                               -WorkingDirectory $demoBackend -PassThru
Write-Info "window opened (pid $($backendWindow.Id)) - it loads the $firstDataset data set, which takes a moment"

# From here on, anything that goes wrong must take the servers down with it.
$windowPids = @($backendWindow.Id)

try {
    # ------------------------------------------------------------------------- 4. start the web UI

    Write-Step "4/5  Starting the web UI in its own window"

    # This is an npm WORKSPACE (frontend, demo/frontend and the Gradle-built lux-shared), so the install
    # runs at the repo root and everything lands in one node_modules there. The lux-shared link is checked
    # as well as the folder: a checkout can have node_modules from before the Kotlin/JS library existed,
    # and then the UI dies at import time on a package npm never linked.
    $installSeconds = 0
    $rootModules = Join-Path $repoRoot 'node_modules'
    if ((-not (Test-Path $rootModules)) -or (-not (Test-Path (Join-Path $rootModules 'lux-shared')))) {
        Write-Info "workspace packages are missing or unlinked - installing first (one-off, a minute or two)"
        $installStart = Get-Date
        Push-Location $repoRoot
        try {
            & npm install --include=dev
            $npmExit = $LASTEXITCODE
        } finally {
            Pop-Location
        }
        $installSeconds = [math]::Round(((Get-Date) - $installStart).TotalSeconds, 1)
        if ($npmExit -ne 0) {
            Write-Bad "npm install failed (exit code $npmExit) - the error is printed above."
            Write-Host "         Check your internet connection or proxy, then run start-lux.bat again." -ForegroundColor Yellow
            exit 1
        }
        Write-Ok "packages installed in $installSeconds s"
    } else {
        Write-Ok "packages already installed (node_modules, lux-shared linked) - skipping npm install"
    }

    # VITE_ENGINE_API tells the web UI where the engine is, so a non-default engine port works too.
    # Set here, not with cmd's "set", because "set VAR=value & next" hands the value a trailing
    # space -- measured 2026-07-25: the UI then built the URL "http://localhost:8090 /datasets",
    # every call failed, and the UI fell back to its static snapshot without saying so.
    $env:VITE_ENGINE_API = "http://localhost:$BackendPort"

    # --strictPort: without it Vite quietly moves to the next free port and the browser opens on
    # nothing.
    $frontendCommand = '/c title LUX web UI - port ' + $FrontendPort +
                       ' & call npm run dev -- --port ' + $FrontendPort + ' --strictPort' +
                       ' & echo. & echo [LUX web UI] this window has stopped - the message above says why. & pause'
    $frontendWindow = Start-Process -FilePath 'cmd.exe' -ArgumentList $frontendCommand `
                                    -WorkingDirectory $frontendDir -PassThru
    $windowPids += $frontendWindow.Id
    Write-Info "window opened (pid $($frontendWindow.Id))"

    # ------------------------------------------------------------------------- 5. wait for both

    Write-Step "5/5  Waiting until both actually answer"
    Write-Info "engine:  http://localhost:$BackendPort/datasets   then /catalog (the data set has to load)"
    Write-Info "web UI:  http://localhost:$FrontendPort/"

    $deadline      = (Get-Date).AddSeconds($TimeoutSeconds)
    $engineUp      = $false   # port answers
    $engineReady   = $false   # data set loaded, so the UI has something to show
    $uiUp          = $false
    $lastReport    = Get-Date

    while ((Get-Date) -lt $deadline) {
        if (-not $engineUp)    { $engineUp    = Test-Answers "http://localhost:$BackendPort/datasets" 3 }
        if ($engineUp -and -not $engineReady) {
            $engineReady = Test-Answers "http://localhost:$BackendPort/catalog?dataset=$firstDataset" 20
        }
        if (-not $uiUp)        { $uiUp        = Test-Answers "http://localhost:$FrontendPort/" 3 }

        if ($engineReady -and $uiUp) { break }

        if (((Get-Date) - $lastReport).TotalSeconds -ge 5) {
            $lastReport = Get-Date
            $engineState = 'starting'
            if ($engineUp)    { $engineState = 'loading data' }
            if ($engineReady) { $engineState = 'ready' }
            $uiState = 'starting'
            if ($uiUp) { $uiState = 'ready' }
            Write-Info "$(Elapsed)s   engine: $engineState   web UI: $uiState"
        }
        Start-Sleep -Milliseconds 500
    }

    if (-not ($engineReady -and $uiUp)) {
        Write-Host ""
        Write-Bad "Gave up after $TimeoutSeconds s: engine ready = $engineReady, web UI ready = $uiUp."
        Write-Host "         Look at the window that did not come up - the error is in it." -ForegroundColor Yellow
        Write-Host "         A slow first run can simply need longer: start-lux.bat -TimeoutSeconds 600" -ForegroundColor Yellow
        exit 1
    }

    $readySeconds = Elapsed
    Write-Ok "both servers answer after $readySeconds s"

    $url = "http://localhost:$FrontendPort/"
    if ($NoBrowser) {
        Write-Info "-NoBrowser: open $url yourself"
    } else {
        Write-Info "opening $url"
        Start-Process $url | Out-Null
    }

    Write-Host ""
    Write-Host "LUX is running." -ForegroundColor Green
    Write-Host "  web UI   $url" -ForegroundColor Green
    Write-Host "  engine   http://localhost:$BackendPort/datasets" -ForegroundColor Green
    Write-Host "  ready in $readySeconds s   (compile $compileSeconds s, npm install $installSeconds s)" -ForegroundColor DarkGray
    Write-Host ""
    Write-Host "Keep this window open. Press Ctrl-C here to stop both servers." -ForegroundColor White
    Write-Host "(Closing this window stops them too. If Windows asks 'Terminate batch job?', answer Y.)" -ForegroundColor DarkGray
    Write-Host ""

    # Hold the window. If a server dies on its own, say so instead of pretending all is well.
    while ($true) {
        Start-Sleep -Seconds 2
        if ((Get-PortOwners $BackendPort).Count -eq 0) {
            Write-Host ""
            Write-Bad "The engine has stopped (port $BackendPort no longer answers). Look at its window."
            break
        }
        if ((Get-PortOwners $FrontendPort).Count -eq 0) {
            Write-Host ""
            Write-Bad "The web UI has stopped (port $FrontendPort no longer answers). Look at its window."
            break
        }
    }
}
finally {
    # Runs on Ctrl-C, on a crash, and on a normal end: never leave half of LUX running.
    Write-Host ""
    Write-Host "Stopping LUX ..." -ForegroundColor Cyan
    Stop-Lux -WindowPids $windowPids -Ports @($BackendPort, $FrontendPort)
    Write-Host "Stopped." -ForegroundColor Cyan
}
