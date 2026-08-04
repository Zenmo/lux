# Index - the code notes

*Everything about the app and the repository lives in this folder. **If you write code on this project, this is the only folder you need** — the other four are boards, house rules, Auke's own planning space, and finished work.*

Start at [[Repo map]], then pick what you need.

| Note | What it answers, and when to open it |
|---|---|
| [[Repo map]] | What lives where in `C:\dev\lux2`, and what talks to what. Open it first. |
| [[The branch and main — why the 208 conflicts are false]] | Why our line of work looks 208 conflicts away from the team's shared line when it is really 6, what `main` has that we do not, and the two commands that repair it. Every git term explained. |
| [[Port completeness register]] | Per subsystem: done, partly done, missing, or deliberately never ported — each line with the place in the code that proves it. |
| [[Contract inventory — the 9 API endpoints]] | What the nine calls between the engine and the web interface actually send today, key by key. |
| [[What the API inventory revealed]] | The eleven measured findings from that inventory — the part a person reads and argues about. |
| [[Evaluation - how much of Erik's API design is built]] | Erik's design for that interface (issue #2), scored point by point against the code: what is built, what is missing, what does the opposite, and a proposed order of work. |
| [[Which side decides what the screen looks like]] | Built from the bottom, one name per piece of software: where the border runs, which six kinds of decision cross it, and which side should be making each. Also: the three places Ate's drawing (issue #13) is more specific than the text it draws. |
| [[Engine requests — what the screens still need from the API]] | Which panels are still empty, and exactly what the server would have to send to fill them. |
| [[Reference — the scripts in this repo]] | The 25 scripts we wrote, what each is for, and whether anything still runs it. |
| [[Readable Java template — Track C]] | The layout and formatting rules the ported Java is held to. Open before reformatting anything. |
| [[Format provenance — Track C]] | Who wrote each backend Java file — which decides whether the formatter is allowed to touch it. |
| [[Never delete a private field from a Jackson-visible class]] | Why a field with zero references can still change every saved file, and how to test before deleting one. |
| [[Design note — recreating the project file (issues 3 + 7)]] | How the input file a user opens could be recreated without AnyLogic. A conversation piece, not a decision. |
| [[Analysis - deploying LUX2 on a Hetzner server]] | What it would take to run this on one of our own servers. Nothing is deployed. |
| [[Machine 2 setup]] | Click by click: getting a second machine able to clone, build, run and demo the app. |
| [[Research - UI text management (NL-EN)]] | How the Dutch and English texts of the interface are managed, and who owns which string. |
| [[UI key screenshots]] | 35 pictures of the app with every text replaced by its row name — read a button, find its row in the word list. |
| [[Research - sun rise and set in 3D-plus mode]] | Can the sun rise and set realistically in the 3D view while the simulation runs, and what would it cost. |
| [[Analysis - shadows on the business park]] | Why the business park looks shadowless while the houses do not - measured, with evening screenshots. |
| [[Kotlin middleware — Track K research]] | Whether a Kotlin layer belongs between the Java engine and the web interface. Research; the decision is open. |
| [[Leidraad charts — parked until content]] | Why two chart buttons were removed, and what has to exist before they come back. |

## The original AnyLogic app

*The subfolder `The original AnyLogic app\` holds the read-off of the model we are copying. **Delta** notes say what changed in the newest version of the original; **spec** notes say what a screen contains, down to the individual control.*

| Note | What it answers, and when to open it |
|---|---|
| [[Reference - AnyLogic screen atlas]] | One row per screenshot: which click produced it, what it shows, which of our components is its counterpart, and the colours measured from the pixels. |
| [[Screenshot list — the 88 captures of the original app]] | Auke's own click list for the 88 screenshots, in his words. |
| [[REMAKE_DELTA — engine]] | What changed in the simulation engine since we ported it, and what must not be copied carelessly. |
| [[REMAKE_DELTA - interface]] | What changed in the interface project: shapes, controls, functions, page order. |
| [[REMAKE_DELTA - results]] | What changed in the results screens, including the new chart-selection system. |
| [[REMAKE_DELTA - demo]] | What changed in the demo project that wires the two together. |
| [[REMAKE_SPEC - Zero_Interface shell]] | The main screen and the tab strip, control by control. |
| [[REMAKE_SPEC - UI_Results header + charts]] | The results header, how it picks a chart, and the two heatmap views. |
| [[REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea]] | The company screen, the energy-hub screen, and the shared tab base. |
| [[REMAKE_SPEC - tabElectricity + tabHeating]] | Those two tabs, page by page, in the order the original adds them. |
| [[REMAKE_SPEC - tabMobility + tabEHub]] | Those two tabs, page by page, in the order the original adds them. |
