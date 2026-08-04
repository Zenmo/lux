# gitstate.ps1 - a plain-language snapshot of this repository's git state.
#
# YOU run this, whenever you like, in any terminal:
#     powershell -NoProfile -File tools\gitstate.ps1
# or just double-click tools\git-state.cmd
#
# It asks git and gh directly and prints the answer, then writes the same report to
# lux2-vault\git-state.md so you can open it in Obsidian. It is READ-ONLY: it changes nothing,
# commits nothing, deletes nothing. It does one network read (git fetch) to know the latest
# from GitHub; if you are offline it just says so and uses what it last knew.
#
# It does not need Claude, and Claude never runs it.

$ErrorActionPreference = 'SilentlyContinue'

# Find the repo from THIS script's own location, so it works no matter where you run it from.
Set-Location (Split-Path $PSScriptRoot -Parent)
$root = git rev-parse --show-toplevel 2>$null
if (-not $root) { Write-Host "Could not find the git repo (script is at $PSScriptRoot)."; exit 1 }
Set-Location $root

$L = New-Object System.Collections.Generic.List[string]
function Add($t) { $L.Add($t) }

Add "# Git state - $(Get-Date -Format 'ddd d MMM yyyy, HH:mm')"
Add ""
Add "Repository: $root"
Add ""

# --- one read from GitHub so the counts below are current ---
$fetch = git fetch --quiet 2>&1
if ($LASTEXITCODE -ne 0) { Add "> Could not reach GitHub just now - the 'not on GitHub' counts below may be stale." ; Add "" }

$branch = git rev-parse --abbrev-ref HEAD 2>$null
Add "You are on branch: **$branch**"
Add ""

# --- 1. Not yet saved to git ---
Add "## Files changed but not yet saved to git"
$dirty = git status --porcelain 2>$null
if (-not $dirty) {
  Add "- clean, nothing unsaved"
} else {
  foreach ($line in ($dirty -split "`n")) {
    if ($line.Trim()) { Add "- ``$line``" }
  }
}
Add ""

# --- 2. Saved locally but not on GitHub (per branch) ---
Add "## Saved here but NOT sent to GitHub yet"
$anyAhead = $false
$refs = git for-each-ref --format='%(refname:short)|%(upstream:short)|%(upstream:track)' refs/heads 2>$null
foreach ($r in ($refs -split "`n")) {
  if (-not $r.Trim()) { continue }
  $p = $r -split '\|'
  $name = $p[0]; $up = $p[1]; $track = $p[2]
  if ($track -match 'ahead (\d+)') {
    $anyAhead = $true
    Add "- **$name** - $($matches[1]) commit(s) saved here that GitHub does not have"
  } elseif (-not $up) {
    $anyAhead = $true
    Add "- **$name** - has never been sent to GitHub (no remote copy)"
  }
}
if (-not $anyAhead) { Add "- everything local is already on GitHub" }
Add ""

# --- 3. Dead / deletable branches ---
Add "## Branches that look done (safe to delete)"
$anyDead = $false
$merged = git branch --merged main --format='%(refname:short)' 2>$null
foreach ($m in ($merged -split "`n")) {
  $m = $m.Trim()
  if ($m -and $m -ne 'main' -and $m -ne "* main") {
    $anyDead = $true; Add "- **$m** - already merged into main"
  }
}
foreach ($r in ($refs -split "`n")) {
  if ($r -match '\[gone\]') {
    $name = ($r -split '\|')[0]
    $anyDead = $true; Add "- **$name** - its GitHub branch was deleted (probably merged already)"
  }
}
if (-not $anyDead) { Add "- none" }
Add ""

# --- 4. Leftover work folders (worktrees) ---
Add "## Extra work folders (worktrees)"
$wt = git worktree list 2>$null
$wtLines = @($wt -split "`n" | Where-Object { $_ -and ($_ -notmatch [regex]::Escape($root) + '\s') })
# list all except the main checkout
$anyWt = $false
foreach ($w in ($wt -split "`n")) {
  if (-not $w.Trim()) { continue }
  if ($w -match 'worktrees') {
    $anyWt = $true; Add "- ``$w``"
  }
}
if (-not $anyWt) { Add "- none (just the main folder)" }
Add ""

# --- 5. Parked (stashed) changes ---
Add "## Parked changes (stashes)"
$stash = git stash list 2>$null
if (-not $stash) { Add "- none" } else {
  foreach ($s in ($stash -split "`n")) { if ($s.Trim()) { Add "- ``$s``" } }
}
Add ""

# --- 6. Open pull requests ---
Add "## Open pull requests on GitHub"
$prs = gh pr list --state open --json number,title,author,mergeable,baseRefName 2>$null | ConvertFrom-Json
if (-not $prs) {
  Add "- none open (or gh not signed in)"
} else {
  foreach ($pr in $prs) {
    $state = switch ($pr.mergeable) {
      'MERGEABLE'   { 'ready to merge' }
      'CONFLICTING' { 'has conflicts - cannot merge yet' }
      default       { 'GitHub still checking' }
    }
    $into = if ($pr.baseRefName -ne 'main') { " (merges into **$($pr.baseRefName)**, not main - waits on that first)" } else { "" }
    Add "- **#$($pr.number)** ($state) - $($pr.title)$into"
  }
}
Add ""

# --- 7. Last time GitHub's main heard from us ---
$last = git log -1 --format='%cr|%ci|%s' origin/main 2>$null
if ($last) {
  $lp = $last -split '\|'
  Add "## GitHub's main branch"
  Add "- newest commit there: $($lp[0]) ($($lp[1]))"
  Add "- which was: $($lp[2])"
  Add ""
}

$text = ($L -join "`r`n")
Write-Output $text
$outFile = Join-Path $root 'lux2-vault\Working now\Git state snapshot.md'
Set-Content -Path $outFile -Value $text -Encoding UTF8
Write-Output ""
Write-Output "(also written to $outFile - open it in Obsidian)"
