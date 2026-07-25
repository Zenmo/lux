# Machine 2 (laptop) setup — click by click

*Written 25 July 2026. Every command below was checked against machine 1 (`C:\dev\lux2`), where this stack runs today: Windows 10 Pro, Git 2.54, GitHub CLI 2.95, Node 26.4.0, OpenJDK 25.0.3, Obsidian 1.12.7, Claude desktop 1.24012.9, Claude Code CLI 2.1.173.*

**What you end up with**: the laptop can clone, build, run and demo LUX v2, edit the vault in Obsidian with the board rendering, and run Claude Code sessions on the backup account.

**Time**: ~45–60 min, of which most is downloading. Nothing here needs machine 1 to be on — everything comes off GitHub.

**Order matters** for steps 1–7. Steps 8–10 are independent of each other.

---

## Step 0 — Before you start

| Check | How | Needed |
|---|---|---|
| Free disk | `Get-PSDrive C` | **~10 GB** (repo 0.7 GB + Gradle cache 0.9 GB + JDK/Node + headroom) |
| RAM | Task Manager → Performance | An anchor run takes **6 GB heap**. Under 16 GB total: run **one** anchor-gated session at a time, never two. |
| Admin rights | needed twice (steps 1 and 2) | yes |
| Phone/2FA | for the GitHub and Claude logins | yes |

---

## Step 1 — Install the tools (PowerShell **as administrator**)

1. Press **Windows key**, type `powershell`.
2. Right-click **Windows PowerShell** → **Run as administrator** → **Yes**.
3. Paste these six lines, one at a time, pressing Enter after each. Each ends with `Successfully installed`.

```powershell
winget install Git.Git
```

```powershell
winget install GitHub.cli
```

```powershell
winget install OpenJS.NodeJS
```

```powershell
winget install Microsoft.OpenJDK.25
```

```powershell
winget install Obsidian.Obsidian
```

```powershell
winget install Anthropic.Claude
```

Optional, if you also want Claude Code in a plain terminal (machine 1 has it):

```powershell
winget install Anthropic.ClaudeCode
```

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
3. Pick `C:\dev\lux2\lux-vault` → **Open**.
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
3. Screenshot every screen/tab/chart from the G4 list into `C:\dev\lux2\lux-vault\assets\remake\` (that folder is deliberately *not* gitignored, so the screenshots reach the other machine).
4. **Abort rule stands: if the model is not open within 30 minutes, stop.** G5 then verifies against the spec and issue #14 instead — that is an honest fallback, not a failure.

---

## Final checklist

| # | Done when | Check |
|---|---|---|
| 1 | Tools installed | `git --version; gh --version; node -v; java -version` all answer |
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
