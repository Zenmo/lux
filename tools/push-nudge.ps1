# push-nudge.ps1 - the "option 2" push reminder (interim, pending the Monday GitHub-workflow talk).
#
# WHAT IT DOES. Runs on every UserPromptSubmit (registered in the user settings.json, next to the
# "commit yourself" reminder). It looks at how many local commits are NOT yet on GitHub and how old
# the oldest one is. It prints NOTHING until that oldest unpushed commit is more than 2 hours old;
# past that, it prints one line reminding the session to run the joint push ritual with Auke.
#
# WHY 2 HOURS. Auke's rule (26 Jul): push to GitHub is a paced, joint ritual - at least once a day,
# and no more often than about every 2 hours. The 2 h floor is enforced here by simply staying quiet
# until then, so the reminder can never ask for a push sooner than that.
#
# THE RITUAL THE LINE ASKS FOR. Show Auke `git log <range>` (what would go up), propose ONE plain
# summary message, and push only on his OK. Commit locally as often as you like - that is free and
# private; this is only about the public push.
#
# SCOPE. Silent in every repo except Zenmo/lux2 (checks the origin URL), so it can live in the global
# user settings without firing anywhere else. Any error -> exit 0, print nothing.

$ErrorActionPreference = 'SilentlyContinue'

$origin = git remote get-url origin 2>$null
if (-not $origin) { exit 0 }
if ($origin -notmatch 'Zenmo/lux2') { exit 0 }

# Unpushed commits: prefer the current branch's own upstream, fall back to origin/main.
$upstream = git rev-parse --abbrev-ref --symbolic-full-name '@{u}' 2>$null
if ($upstream) { $range = "$upstream..HEAD" } else { $range = "origin/main..HEAD" }

$countRaw = git rev-list --count $range 2>$null
if (-not $countRaw) { exit 0 }
$count = [int]$countRaw
if ($count -lt 1) { exit 0 }

# Age of the OLDEST unpushed commit (committer timestamp, Unix seconds UTC).
$oldest = git log $range --format=%ct 2>$null | Select-Object -Last 1
if (-not $oldest) { exit 0 }

$now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$ageSec = $now - [int64]$oldest
$floorSec = 7200   # 2 hours
if ($ageSec -lt $floorSec) { exit 0 }

$h = [math]::Floor($ageSec / 3600)
$m = [math]::Floor(($ageSec % 3600) / 60)
Write-Output "[push-nudge] $count local commit(s) not yet on GitHub; oldest is ${h}h ${m}m old (past the 2 h floor). Good moment for the joint push ritual: show Auke ``git log $range``, propose ONE plain summary message, and push only on his OK. Local commits stay free and private - this is only about the public push."
