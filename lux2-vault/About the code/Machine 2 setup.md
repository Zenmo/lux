# Machine 2 (laptop) setup — click by click

*Written 25 July 2026. Every command below was checked against machine 1 (`C:\dev\lux2`), where this stack runs today: Windows 10 Pro, Git 2.54, GitHub CLI 2.95, Node 26.4.0, OpenJDK 25.0.3, Obsidian 1.12.7, Claude desktop 1.24012.9, Claude Code CLI 2.1.173.*

**What you end up with**: the laptop can clone, build, run and demo LUX v2, edit the vault in Obsidian with the board rendering, and run Claude Code sessions on the backup account.

**Time**: ~45–60 min on a bare machine, of which most is downloading — much less if the laptop already has most of it. **Start with step 1a: it tells you what is already there, so you install only what is missing.** Nothing here needs machine 1 to be on — everything comes off GitHub.

**Order matters** for steps 1a–7. Steps 8–10 are independent of each other.

---

## The fast path — let Claude Code do it

If Claude Code already runs on the laptop, you do not have to work through steps 1a–7 by hand. Paste **this one prompt** into a Claude Code session there and it does the whole chain, checking as it goes:

```
Set this machine up for LUX v2. Work in order and check as you go:

1. Inventory: git, gh, node, npm, java (JDK 17+). Report the versions in a table and
   name what is missing — do NOT install anything yourself, winget needs admin; I do
   that part.
2. Run `gh auth status`. If I am not logged in, stop and tell me (I run `gh auth login`
   myself, it needs a browser).
3. Clone https://github.com/Zenmo/lux2 into exactly C:\dev\lux2 (that path is used
   verbatim throughout the project's notes).
4. Fetch the survey fixture — it is gitignored in lux2 but committed in the old repo:
   gh api -H "Accept: application/vnd.github.raw" repos/Zenmo/LUX_Refactor/contents/spike/fixtures/survey_fixture_businesspark.json
   Write it to C:\dev\lux2\spike\fixtures\survey_fixture_businesspark.json using bash
   redirection (Git Bash), NOT PowerShell's `>` — PowerShell adds a BOM and corrupts it.
   Verify: size 3318939 bytes, sha256
   c23cfb5ce1109a47991f3f64bab3bcdfd06c4191111efffe2aa2d7978914165e
5. Start the backend in the background: cd backend; .\gradlew.bat :merged:runCatalogServer
   The first run downloads Gradle — allow several minutes. Expect ~223 grid connections,
   a balance closure around 1.46e-11 MWh, and port 8080 answering /catalog.
6. Start the frontend in the background: cd frontend; npm install --include=dev;
   npm run dev — then check http://localhost:5175/ loads, KPIs are filled and the
   browser console has 0 errors.
7. Report one table: found / installed / failed, with the measured numbers.
8. Finally read C:\dev\lux2\lux2-vault\Machine 2 setup.md and tell me which steps still
   need me personally.
```

### Can't copy-paste between the two machines? Then type these two lines

The prompt above does not have to be typed over: **the guide travels with the repo**, so clone first and let the session read it.

1. In PowerShell on the laptop:

```powershell
gh repo clone Zenmo/lux2 C:\dev\lux2
```

2. In the Claude Code session on the laptop, type one sentence:

```
read C:\dev\lux2\lux2-vault\Machine 2 setup.md and do the fast path
```

That is all the typing there is — the session then has the fixture command, the hashes and the expected numbers in front of it. (If step 1 fails on a login: `gh auth login`, or `git clone https://github.com/Zenmo/lux2 C:\dev\lux2` and log in when Windows asks.)

*Third route if you prefer reading over typing: open this note on github.com/Zenmo/lux2 in the laptop's browser — the code blocks there have a copy button.*

**What it cannot do for you** (four things, all because they need a click or a password):

| Not delegable | Why | Step |
|---|---|---|
| `winget install …` | needs an elevated (admin) window | 1b |
| `gh auth login` | browser + one-time code | 3 |
| Obsidian "Trust author" | a dialog in the app | 8 |
| Claude sign-in on the backup account, AnyLogic | account/licence | 9, 10 |

So the realistic split: the session reports what is missing, you run the handful of winget lines and the GitHub login, and it does clone + fixture + build + verification. Steps 1a–7 below are the manual fallback for when you would rather not have a session drive it.

*Written from machine 1. If the session reports something different from what stands here, believe the session.*

> **Run on the laptop, 25 July evening — and the headline is that steps 1b and 5 were not needed at all.**
> The laptop already had OpenJDK **25.0.3** (`C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot`, on the machine PATH with `JAVA_HOME` set), GitHub CLI **2.96.0**, Node v24.18.0, npm 11.16.0, the repo, and the survey fixture byte-exact. **Nothing was installed; no machine setting was changed.**
>
> **The one trap worth knowing**: a Claude Code session started *before* a winget install keeps the old environment, so its shells report `java`/`gh` as `MISSING` while a fresh terminal finds them. The inventory in step 1a is then wrong about the machine and right about the session. Check `C:\Program Files\Microsoft\` and `C:\Program Files\GitHub CLI\` on disk before believing a `MISSING` row, and **restart Claude Code rather than installing anything twice**.
>
> Measured after that: `:merged:classes` **BUILD SUCCESSFUL in 19 s** · engine ready in **13,314 ms**, **225 active GCs**, balance **−7.28e-11 MWh** · UI on 5175, **0 console errors**, KPIs agreeing with the engine to the digit. Step 6's machine-1 figures (223 GCs, 1.46e-11) therefore do **not** reproduce exactly — 28 PRs landed in between, so the difference is expected but **unexplained, not investigated**. Still open on the laptop: `gh auth login` and the step-2 execution policy (card **A-22**).

---

## Step 0 — Before you start

| Check | How | Needed |
|---|---|---|
| Free disk | `Get-PSDrive C` | **~10 GB** (repo 0.7 GB + Gradle cache 0.9 GB + JDK/Node + headroom) |
| RAM | Task Manager → Performance | An anchor run takes **6 GB heap**. Under 16 GB total: run **one** anchor-gated session at a time, never two. |
| Admin rights | needed twice (steps 1b and 2) — and only if something is actually missing | yes |
| Phone/2FA | for the GitHub and Claude logins | yes |

---

## Step 1a — First: what do you already have?

**Rule: install nothing that is already there.** `winget install` on a package that exists turns into an *upgrade* — which is exactly what you don't want mid-marathon (a Node or JDK bump changes the machine under the running work). Run the inventory, then install only the `MISSING` rows.

1. Windows key → type `powershell` → Enter (a **normal** window, no admin needed).
2. Type `notepad $HOME\check-lux.ps1` → Enter → **Yes** to create it.
3. Paste this in, save (Ctrl+S), close Notepad:

```powershell
$rows = @()
$cli = @(
  @{N='Git';         C='git';    A='--version'},
  @{N='GitHub CLI';  C='gh';     A='--version'},
  @{N='Node.js';     C='node';   A='-v'},
  @{N='npm';         C='npm';    A='-v'},
  @{N='Java (JDK)';  C='java';   A='-version'},
  @{N='Claude Code'; C='claude'; A='--version'}
)
foreach ($t in $cli) {
  if (Get-Command $t.C -ErrorAction SilentlyContinue) {
    $v = (& $t.C $t.A 2>&1 | ForEach-Object { $_.ToString() } | Select-Object -First 1)
    $rows += [pscustomobject]@{ Tool=$t.N; Status='OK'; Detail=$v.Trim() }
  } else {
    $rows += [pscustomobject]@{ Tool=$t.N; Status='MISSING'; Detail='not on PATH' }
  }
}
$installed = winget list 2>$null | Out-String
foreach ($a in @(@{N='Obsidian';Id='Obsidian.Obsidian'}, @{N='Claude (desktop)';Id='Anthropic.Claude'})) {
  $rows += [pscustomobject]@{ Tool=$a.N; Status=$(if ($installed -match [regex]::Escape($a.Id)) {'OK'} else {'MISSING'}); Detail=$a.Id }
}
$rows += [pscustomobject]@{ Tool='Script execution'; Status=$(if ((Get-ExecutionPolicy) -in 'RemoteSigned','Unrestricted','Bypass') {'OK'} else {'FIX'}); Detail=(Get-ExecutionPolicy) }
$gh = (gh auth status 2>&1 | Out-String)
$rows += [pscustomobject]@{ Tool='GitHub login'; Status=$(if ($gh -match 'Logged in') {'OK'} else {'MISSING'}); Detail=(($gh -split "`n" | Where-Object {$_ -match 'Logged in|not logged'} | Select-Object -First 1) -replace '\s+',' ').Trim() }
$rows += [pscustomobject]@{ Tool='Git identity'; Status=$(if (git config --global user.email) {'OK'} else {'MISSING'}); Detail="$(git config --global user.name) <$(git config --global user.email)>" }
$rows += [pscustomobject]@{ Tool='Repo C:\dev\lux2'; Status=$(if (Test-Path C:\dev\lux2\README.md) {'OK'} else {'MISSING'}); Detail=$(if (Test-Path C:\dev\lux2\.git) { (git -C C:\dev\lux2 log --oneline -1) } else { 'not cloned' }) }
$fx = 'C:\dev\lux2\spike\fixtures\survey_fixture_businesspark.json'
if (Test-Path $fx) {
  $h = (Get-FileHash $fx -Algorithm SHA256).Hash.ToLower()
  $ok = $h -eq 'c23cfb5ce1109a47991f3f64bab3bcdfd06c4191111efffe2aa2d7978914165e'
  $rows += [pscustomobject]@{ Tool='Survey fixture'; Status=$(if ($ok) {'OK'} else {'BAD HASH'}); Detail="$((Get-Item $fx).Length) B" }
} else {
  $rows += [pscustomobject]@{ Tool='Survey fixture'; Status='MISSING'; Detail='step 5' }
}
$rows | Format-Table -AutoSize
```

4. Run it:

```powershell
powershell -ExecutionPolicy Bypass -File $HOME\check-lux.ps1
```

**How to read it** — a table of 13 rows. Machine 1 answers `OK` on all of them; the laptop tells you exactly which steps you still need:

| Row | If `MISSING` / `FIX` | Also note |
|---|---|---|
| Git · GitHub CLI · Node.js · npm · Java (JDK) · Claude Code · Obsidian · Claude (desktop) | install it in **step 1b** | `npm` `MISSING` while Node is `OK` = just a stale terminal |
| Script execution (`FIX`) | do **step 2** | `RemoteSigned`, `Unrestricted` or `Bypass` all count as OK |
| GitHub login | do **step 3** | shows which account you are logged in as |
| Git identity | do **step 3** | should read `Auke Hoekstra <auke@aukehoekstra.nl>` |
| Repo `C:\dev\lux2` | do **step 4** | otherwise shows the newest commit you have |
| Survey fixture | do **step 5** | `BAD HASH` = redo step 5 in Git Bash |

Re-run this script whenever you want; it changes nothing.

*(Nothing to do with Claude Code: the script only reads. It runs before step 2 because of the `-ExecutionPolicy Bypass` in the command.)*

---

## Step 1b — Install only the `MISSING` ones (PowerShell **as administrator**)

1. Press **Windows key**, type `powershell`.
2. Right-click **Windows PowerShell** → **Run as administrator** → **Yes**.
3. Run only the lines for tools the inventory called `MISSING`, one at a time. Each ends with `Successfully installed`.

```powershell
winget install --exact --id Git.Git --source winget
```

```powershell
winget install --exact --id GitHub.cli --source winget
```

```powershell
winget install --exact --id OpenJS.NodeJS --source winget
```

```powershell
winget install --exact --id Microsoft.OpenJDK.25 --source winget
```

```powershell
winget install --exact --id Obsidian.Obsidian --source winget
```

```powershell
winget install --exact --id Anthropic.Claude --source winget
```

Optional, only if you also want Claude Code in a plain terminal:

```powershell
winget install --exact --id Anthropic.ClaudeCode --source winget
```

**winget messages you can ignore.** If a tool is already there, winget will say something along the lines of *"Found an existing package already installed"* and then either upgrade it or report that there is no applicable upgrade — both are harmless, but it is not what you want on a working machine, which is why step 1a comes first. Two more that mean "already fine, leave it": *"No newer package versions are available"*, and a complaint that the **install technology differs** (the tool was installed outside winget — Git installed by GitHub Desktop, Node by an .msi). In all these cases: **stop, don't force it.** The only verdict that counts is the inventory row, and if that says `OK` with a sane version, you are done with that tool.

*Exact wording varies per winget version — unverified on your laptop; the rule "trust the inventory row, not the winget sentence" does not.*

4. **Close this window.** The PATH only updates in *new* terminals — skipping this is the number-one cause of "java is not recognized" in step 6.

---

## Step 2 — Allow script execution (still as administrator)

`npm` on Windows is a PowerShell script, so it will not start under the default policy.

1. Open a **new** administrator PowerShell (same click path as step 1).
2. Run:

```powershell
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope LocalMachine
```

3. Type `Y` → Enter.

*(The repo README says `Unrestricted`. `RemoteSigned` is enough for npm and Gradle, and does not let unsigned downloaded scripts run — use it unless something actually breaks.)*

Close the admin window. **Everything from here on runs in a normal, non-admin PowerShell.**

---

## Step 3 — Verify the tools, then log in to GitHub

Open a normal PowerShell (Windows key → `powershell` → Enter) and check all four:

```powershell
git --version; gh --version; node -v; java -version
```

Expected: a version line for each (Git 2.5x, gh 2.9x, `v26.x`, `openjdk version "25...`). Any "not recognized" → you are in an old terminal; close it and open a new one.

Set your commit identity — **the same as on machine 1**, so the history stays one person:

```powershell
git config --global user.name "Auke Hoekstra"
```

```powershell
git config --global user.email "auke@aukehoekstra.nl"
```

Log in to GitHub:

```powershell
gh auth login
```

Answer the prompts with the arrow keys + Enter:

| Prompt | Answer |
|---|---|
| What account do you want to log into? | **GitHub.com** |
| What is your preferred protocol for Git operations? | **HTTPS** |
| Authenticate Git with your GitHub credentials? | **Yes** |
| How would you like to authenticate GitHub CLI? | **Login with a web browser** |

It shows a one-time code like `ABCD-1234`. Copy it, press **Enter**, the browser opens → paste the code → **Continue** → **Authorize github** → close the tab.

Verify:

```powershell
gh auth status
```

Expect `Logged in to github.com account <you>` and `- Token scopes: … 'repo' …`.

---

## Step 4 — Clone the repo to the same path as machine 1

The path matters: the vault, the plans and the session prompts all say `C:\dev\lux2`.

```powershell
New-Item -ItemType Directory -Force C:\dev | Out-Null; gh repo clone Zenmo/lux2 C:\dev\lux2
```

Verify:

```powershell
cd C:\dev\lux2; git log --oneline -1; git status --short
```

Expect the newest commit line and an (almost) empty status.

---

## Step 5 — Fetch the survey fixture (not in git)

The 3.2 MB survey fixture is deliberately gitignored in lux2 (`spike/` is a scratch dir), but the engine's survey branch **NPEs without it**. It lives in the old repo, and one command pulls just that file — no 1.9 GB clone needed.

**Use Git Bash for this one command**, not PowerShell: PowerShell's `>` re-encodes the file and adds a BOM (measured: 3,318,944 bytes instead of 3,318,939 — the fixture must be byte-exact).

1. Windows key → type `Git Bash` → Enter.
2. Paste:

```bash
mkdir -p /c/dev/lux2/spike/fixtures && gh api -H "Accept: application/vnd.github.raw" "repos/Zenmo/LUX_Refactor/contents/spike/fixtures/survey_fixture_businesspark.json" > /c/dev/lux2/spike/fixtures/survey_fixture_businesspark.json && sha256sum /c/dev/lux2/spike/fixtures/survey_fixture_businesspark.json
```

**Expected hash — must match exactly:**

```
c23cfb5ce1109a47991f3f64bab3bcdfd06c4191111efffe2aa2d7978914165e
```

If it differs: delete the file and repeat in Git Bash (not PowerShell). Close Git Bash afterwards.

*(The two trip-pattern CSVs that go with the fixture are committed since `97eb321`, so the clone already has them.)*

---

## Step 6 — Start the backend

In PowerShell:

```powershell
cd C:\dev\lux2\backend; .\gradlew.bat :merged:runCatalogServer
```

The **first** run downloads Gradle and the dependencies — several minutes, lots of scrolling. Later runs start in seconds.

**What you should see** (measured on machine 1, 25 July):

- `223` grid connections built
- balance closure `1.46e-11 MWh` (must be far below 1e-6)
- a full year run in `9.6 s` — *the laptop will be slower; that is fine, the numbers must match, the seconds need not*
- the server listening on **port 8080**

Leave this window open — the server has to keep running.

Second check, in a **new** PowerShell window:

```powershell
curl.exe -s http://localhost:8080/catalog | Select-Object -First 1
```

Expect JSON, not an error.

---

## Step 7 — Start the frontend

In that second PowerShell window:

```powershell
cd C:\dev\lux2\frontend; npm install --include=dev
```

Then:

```powershell
npm run dev
```

Open **http://localhost:5175/** in the browser.

**What you should see**: the map with the business park, KPI cards filled with numbers (not dashes), and — press **F12** → **Console** — **0 errors**. If the KPIs are empty, the backend in step 6 is not running or died.

That is the whole stack. `Ctrl+C` in each window stops it.

---

## Step 8 — Obsidian (the vault)

1. Start **Obsidian**.
2. **Open folder as vault**.
3. Pick `C:\dev\lux2\lux2-vault` → **Open**.
4. A dialog says the vault contains plugins/themes from a third party: choose **Trust author and enable plugins**. Without this the Kanban board shows as raw markdown and the theme is missing.
5. Open **[[Start here]]**, then **Personal (Auke) → Auke's board** — it should render as four kanban columns.

The vault config, the Kanban plugin and the theme are committed, so this needs no further setup. Only your window layout is per-machine.

---

## Step 9 — Claude Code on the backup account

**Rule from the plan: one account per machine.** Machine 1 keeps the main account; the laptop uses the backup 20x account. If one throttles, new sessions move to the other machine — no juggling of identities inside one machine.

1. Start **Claude** (the desktop app installed in step 1).
2. **Sign in** → the browser opens → log in **with the backup account** (if the browser is still signed in as the main account, use a private window, or sign out there first).
3. In the app: open the folder **`C:\dev\lux2`** as the working directory.
4. Check which identity you are on before starting real work — in the session, type:

```
/status
```

5. Give the laptop the same standing instruction and theme as machine 1. Create the file `C:\Users\<you>\.claude\settings.json` with exactly this content:

```json
{
  "hooks": {
    "UserPromptSubmit": [
      {
        "hooks": [
          {
            "type": "command",
            "command": "powershell -NoProfile -Command \"Write-Output '[staande opdracht - committen] Rond je deze beurt een eenheid werk af, commit die dan ZELF, zonder te vragen. Bewaar alleen de bestanden die JIJ gewijzigd hebt (git add per bestandsnaam). Commit geen bestanden van een klus die rood is.'\""
          }
        ]
      }
    ]
  },
  "autoUpdatesChannel": "latest",
  "skipWorkflowUsageWarning": true,
  "theme": "dark-daltonized"
}
```

Quickest way: in PowerShell, `notepad $HOME\.claude\settings.json`, paste, save. (If `.claude` does not exist yet, start Claude once first — it creates it.)

6. `CLAUDE.md` and the working agreement come with the repo, so a session on the laptop starts with the same rules.

**What machine 2 may run**: repo-self-sufficient tracks. Anchor-gated sessions are allowed but **≤1 at a time** on a 16 GB machine (6 GB heap each). Coordination between the machines runs over `origin` — no shared filesystem.

---

## Step 10 — AnyLogic (only if you want to do the remake capture here)

Not needed for anything above; the marathon does not gate on it.

The capture session needs AnyLogic **plus a licence**. Machine 1 has AnyLogic Professional 8.9.6 installed; a laptop install needs its own licence seat, so **the capture is normally done on machine 1**. Only if you do want it on the laptop:

1. `winget install AnyLogic.AnyLogic.Professional` (or the University edition you have a seat for).
2. Clone the three remake repos, then in AnyLogic: **File → Open** the demo model, and add both `main_UI-remake` repos via **Properties → Dependencies → Add library**.
3. Screenshot every screen/tab/chart from the G4 list into `C:\dev\lux2\lux2-vault\assets\remake\` (that folder is deliberately *not* gitignored, so the screenshots reach the other machine).
4. **Abort rule stands: if the model is not open within 30 minutes, stop.** G5 then verifies against the spec and issue #14 instead — that is an honest fallback, not a failure.

---

## Final checklist

| # | Done when | Check |
|---|---|---|
| 1 | Tools installed | the step-1a inventory shows no `MISSING` in the first eight rows |
| 2 | Scripts allowed | `Get-ExecutionPolicy -Scope LocalMachine` → `RemoteSigned` |
| 3 | GitHub logged in | `gh auth status` → logged in, `repo` scope |
| 4 | Repo cloned | `C:\dev\lux2\README.md` exists |
| 5 | Fixture in place | sha256 = `c23cfb5c…14165e` |
| 6 | Backend runs | 223 GCs, balance 1.46e-11, port 8080 answers |
| 7 | Frontend runs | localhost:5175, KPIs filled, 0 console errors |
| 8 | Vault opens | Auke's board renders as four columns |
| 9 | Claude Code ready | `/status` shows the **backup** account, cwd `C:\dev\lux2` |
| 10 | *(optional)* AnyLogic | model opens, or aborted after 30 min |

---

## If it goes wrong

| Symptom | Cause | Fix |
|---|---|---|
| `winget install` fails or refuses | the tool is already installed (possibly outside winget) | check the step-1a row: `OK` → skip it, you need nothing. Never force a reinstall of something that works |
| `winget` itself not recognized | App Installer missing (rare on Win10/11) | install **App Installer** from the Microsoft Store, or download the tools from their own sites |
| `'java' is not recognized` | old terminal, stale PATH | close every terminal, open a new one |
| `npm : cannot be loaded because running scripts is disabled` | step 2 skipped | redo step 2 as administrator |
| `gh repo clone` → 404 | not logged in, or no access to the Zenmo org | `gh auth status`; if fine, the org has to grant access |
| Gradle stalls at "Downloading…" | first run, big downloads | let it run; only worry after ~10 min of no progress |
| `Address already in use: 8080` / `5175` | old process still up | close the other terminal window, or reboot |
| Engine NPE at `J_ActivityTrackerTrips` | fixture missing or corrupted | redo step 5, check the hash |
| Board shows as raw markdown | Restricted mode in Obsidian | Settings → Community plugins → **Turn on**, enable Kanban |
| Claude session on the wrong account | browser was signed in as machine 1's account | `/logout`, then `/login` in a private browser window |

---

*Numbers marked "measured on machine 1" come from the 25 July verification run; timings on the laptop will differ, the balance and GC counts must not. Anything not verified here is marked as such.*
