#!/bin/sh
# board.sh — the one writer path for the two marathon notes, and nothing else.
#   usage:  bash tools/board.sh refresh          rewrite the machine-heartbeat blocks, commit+push if substance changed
#           bash tools/board.sh land "message"   commit+push hand edits to the two notes (and only them)
#           bash tools/board.sh digest           print the instruments a session needs to hand-write a refresh
#           bash tools/board.sh watch [seconds]  refresh forever, one line per tick (default 300 s)
#
# Contract with other jobs: this script stages nothing, touches no file but the two notes below, and
# commits by pathspec (git commit -- <notes>), so another session's staged or dirty files can never
# ride along.  The only contention point is a mkdir lock that ONLY board-writers take (stale after
# 180 s, waited on for max 20 s) — a job that doesn't touch these notes never waits on anything.
# Auto commits carry [skip ci]: these are vault-only by construction.
#
# Substance rule: every refresh rewrites the blocks ON DISK (Obsidian shows a fresh stamp), but a
# commit happens only when a fact beyond the clock changed (main moved, a PR merged/opened/closed,
# a worktree appeared/advanced/vanished).  So the history gets a commit per event, not per tick.
# Exit 0 ok · 2 needs a human (rebase conflict / wrong branch / no markers) · 5 lock busy (tick skipped).

set -u
N1="lux-vault/Plans/LIVE - marathon progress board.md"
N2="lux-vault/Plans/Marathon 25-26 July and week plan.md"
GO_LOCAL="2026-07-25 11:30:00 +0200"
GO_UTC="2026-07-25T09:30:00Z"           # same instant, for GitHub's mergedAt stamps
STALE_S=180; WAIT_TRIES=40              # lock: stale after 180 s, wait 40 x 0.5 s = 20 s

root=$(git rev-parse --show-toplevel 2>/dev/null) || { echo "board: not in a git repo"; exit 2; }
cd "$root" || exit 2
LOCK="$root/.git/marathon-board.lock"
FACTS="$root/.git/marathon-board.facts"
have_lock=0
cleanup() { [ "$have_lock" = 1 ] && rm -rf "$LOCK"; }
trap cleanup EXIT INT TERM

lock() {
    i=0
    while [ $i -lt $WAIT_TRIES ]; do
        if mkdir "$LOCK" 2>/dev/null; then have_lock=1; echo $$ > "$LOCK/pid"; return 0; fi
        age=$(( $(date +%s) - $(stat -c %Y "$LOCK" 2>/dev/null || date +%s) ))
        [ "$age" -gt $STALE_S ] && { rm -rf "$LOCK"; continue; }
        sleep 0.5; i=$((i+1))
    done
    echo "board: lock busy >20 s (pid $(cat "$LOCK/pid" 2>/dev/null || echo '?')) — skipped"; return 1
}

on_main() {
    b=$(git symbolic-ref --short HEAD 2>/dev/null)
    [ "$b" = "main" ] && return 0
    echo "board: shared checkout is on '$b', not main — refusing to commit the board there"; return 1
}

humanize() {  # seconds -> "7 min" / "2 h 51"
    s=$1; m=$(( s / 60 ))
    if [ $m -lt 90 ]; then echo "$m min"; else echo "$(( m / 60 )) h $(printf '%02d' $(( m % 60 )))"; fi
}

# ---- facts (read-only; fetches origin, never touches the working tree) --------------------------
gather() {
    git fetch --quiet origin 2>/dev/null || echo "board: fetch failed — counting against the last known origin" >&2
    NOW_HM=$(date '+%a %d %b %H:%M'); NOW_S=$(date +%s)
    ELAPSED=$(humanize $(( NOW_S - $(date -d "$GO_LOCAL" +%s) )))
    OH=$(git rev-parse --short origin/main)
    # "work" = the last landing that is not the board's own bookkeeping — otherwise every heartbeat
    # commit would count as news and the next tick would commit again, forever.
    work=$(git log --first-parent -200 --format='%h|%ct' --invert-grep --grep='^board: ' origin/main | head -1)
    WORK_SHA=${work%%|*}
    WORK_AGE=$(humanize $(( NOW_S - ${work##*|} )))
    LANDINGS=$(git log --first-parent --since="$GO_LOCAL" --format='%s' origin/main | grep -cv '^board: ')
    MERGED=$(gh pr list --state merged --limit 200 --json mergedAt \
        --jq "[.[] | select(.mergedAt >= \"$GO_UTC\")] | length" 2>/dev/null || echo "gh?")
    OPEN=$(gh pr list --state open --json number --jq '[.[].number] | map("#\(.)") | join(", ")' 2>/dev/null || echo "gh?")
    [ -z "$OPEN" ] && OPEN="none"
    WTS=""; WT_SIG=""; WT_N=0
    for wt in $(git worktree list --porcelain | sed -n 's/^worktree //p'); do
        [ "$wt" = "$root" ] && continue
        br=$(git -C "$wt" symbolic-ref --short HEAD 2>/dev/null || echo detached)
        sha=$(git -C "$wt" rev-parse --short HEAD 2>/dev/null) || continue
        age=$(humanize $(( NOW_S - $(git -C "$wt" log -1 --format=%ct HEAD) )))
        WTS="$WTS$br $age · "; WT_SIG="$WT_SIG$sha,"; WT_N=$((WT_N+1))
    done
    WTS=${WTS%" · "}; [ $WT_N -eq 0 ] && WTS="none"
    DIRTY=$(git status --porcelain | grep -cv "lux-vault/Plans/\(LIVE - marathon\|Marathon 25-26\)")
    SUBSTANCE="$WORK_SHA|$LANDINGS|$MERGED|$OPEN|$WT_SIG"
}

# ---- block rewrite: everything outside the markers is untouched, byte for byte ------------------
put_block() {  # $1 note file, $2 file holding the new inside-the-markers content
    grep -q "AUTOBEAT:BEGIN" "$1" && grep -q "AUTOBEAT:END" "$1" \
        || { echo "board: no AUTOBEAT markers in $1 — refusing to touch it"; return 1; }
    cr=""; head -c 400 "$1" | grep -q "$(printf '\r')" && cr=$(printf '\r')
    awk -v newfile="$2" -v cr="$cr" '
        /AUTOBEAT:BEGIN/ { print; while ((getline l < newfile) > 0) print l cr; skip=1; next }
        /AUTOBEAT:END/   { skip=0 }
        skip != 1        { print }
    ' "$1" > "$1.autobeat.tmp" && mv "$1.autobeat.tmp" "$1"
}

# ---- landing: pathspec commit of the two notes, push with one rebase retry ----------------------
commit_push() {  # $1 message
    on_main || return 2
    if [ -n "$(git status --porcelain -- "$N1" "$N2")" ]; then
        git commit --quiet -m "$1 [skip ci]" -- "$N1" "$N2" || { echo "board: commit failed"; return 2; }
        echo "board: committed $(git rev-parse --short HEAD) — $1"
    else
        echo "board: nothing to commit in the two notes"
    fi
    ahead=$(git rev-list --count origin/main..main)
    [ "$ahead" = 0 ] && return 0
    for try in 1 2 3; do
        git push --quiet origin main 2>/dev/null && { echo "board: pushed"; return 0; }
        git -c rebase.autoStash=true pull --rebase --quiet origin main || {
            git rebase --abort 2>/dev/null
            echo "board: rebase conflict — origin changed these notes too; merge by hand"; return 2; }
    done
    echo "board: push failed 3x — commit stays local, next land carries it"; return 0
}

case "${1:-}" in
refresh)
    lock || exit 5
    gather
    tmp=$(mktemp)
    printf '> ⏱️ **Machine heartbeat — %s** · GO 11:30 → **%s** in · **%s PRs merged** since GO · open: %s · last work landed `%s`, **%s** ago · **%s work landings** on `main` since GO · worktrees: %s · checkout: %s non-board files modified/untracked\n' \
        "$NOW_HM" "$ELAPSED" "$MERGED" "$OPEN" "$WORK_SHA" "$WORK_AGE" "$LANDINGS" "$WTS" "$DIRTY" > "$tmp"
    put_block "$N1" "$tmp" || { rm -f "$tmp"; exit 2; }
    printf '*⏱️ Live (auto, %s): **%s PRs merged** since GO · open %s · last work landed `%s` (%s ago) — the follow-along screen is [[LIVE - marathon progress board]].*\n' \
        "$NOW_HM" "$MERGED" "$OPEN" "$WORK_SHA" "$WORK_AGE" > "$tmp"
    put_block "$N2" "$tmp" || { rm -f "$tmp"; exit 2; }
    rm -f "$tmp"
    if [ "$SUBSTANCE" = "$(cat "$FACTS" 2>/dev/null)" ]; then
        echo "board: $NOW_HM — no substance change, disk stamp only"
    else
        commit_push "board: heartbeat $(date +%H:%M) — $MERGED PRs merged since GO, open $OPEN, last work $WORK_SHA" || exit 2
        printf '%s' "$SUBSTANCE" > "$FACTS"
    fi
    ;;
land)
    lock || exit 5
    commit_push "${2:-board: hand refresh $(date +%H:%M)}"
    ;;
digest)
    gather
    echo "== board digest $NOW_HM · GO+$ELAPSED · main $OH · last work $WORK_SHA ($WORK_AGE ago) · $LANDINGS work landings · $MERGED merged · open $OPEN"
    echo "== worktrees: $WTS"
    echo "== last 12 landings on origin/main:"
    git log --first-parent -12 --format='   %h %ad %s' --date=format:'%H:%M' origin/main
    echo "== dirty in shared checkout ($DIRTY non-board):"
    git status --porcelain | sed 's/^/   /'
    echo "== last 3 CI runs:"
    gh run list -L 3 --json displayTitle,conclusion,status --jq '.[] | "   \(if .conclusion == "" or .conclusion == null then .status else .conclusion end)  \(.displayTitle)"' 2>/dev/null || echo "   gh unavailable"
    ;;
watch)
    interval=${2:-300}
    echo "board: watcher up, every $interval s (stop: kill this process; restart: bash tools/board.sh watch $interval)"
    while :; do
        bash "$0" refresh
        sleep "$interval"
    done
    ;;
*)
    sed -n '2,9p' "$0"; exit 2 ;;
esac
