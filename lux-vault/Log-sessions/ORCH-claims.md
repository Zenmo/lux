# Session claims (deconfliction between orchestrator sessions)

- 13:0x — STRATEGIST session (the one that launched P0/K1/G0/G1/G2/G3/G4-1/G4-2) LAUNCHES **Track A** (comment reinstatement, Classes set MINUS: OL_*.java, J_EAFuelVehicle, J_AssetsMetaData, J_AVGC_data, and minus C-trial set) and **Track C** (template + provenance notes now; trial on its named 10-file set after A's first merged batch; full run overnight, exclusive slot).
- LIVE board + merge watching + heartbeat = the OTHER orchestrator session (unchanged).
- Track F (loader split, open PR for Ate) = NOT yet launched by anyone; strategist launches it tonight after C-trial unless claimed here first.

## Track C — the C-trial 10-file set (CLAIMED, 25 Jul)

Track C claims exactly these ten files in `backend\merged\src\main\java\energy\lux\model\` for its trial. **Track A must exclude all ten** (Track C's commit 1 reformats them mechanically; the AnyLogic comments are already present verbatim in these files, so there is nothing for A to restore here — running A on them would be double work and a guaranteed conflict).

| # | File | lines | why it is in the set |
|---|---|---|---|
| 1 | `J_HeatingManagementHeatpumpOffPeak.java` | 401 | worst mixed indentation in the clean set (197 tab-indented lines vs 169 space-indented), 66 trailing-whitespace lines, 71 lines over 100 cols — the showcase |
| 2 | `J_EAEV.java` | 330 | EV charging; 249 tab lines |
| 3 | `J_ElectrolyserManagementPowerSurplus.java` | 286 | 55 tab / 206 space — the opposite mix |
| 4 | `J_HeatingManagementPIcontrol.java` | 281 | control loop with serial FP accumulation |
| 5 | `J_BatteryManagementPeakShavingForecast.java` | 244 | forecast loop — exercises the loop call-order check |
| 6 | `J_LoadDurationCurves.java` | 220 | sorting + array loops |
| 7 | `ZeroTimeSeries.java` | 214 | the serial FP-summation type itself; 158 tab lines |
| 8 | `J_ChargePoint.java` | 214 | collection-creation order |
| 9 | `J_TimeParameters.java` | 189 | 140 tab lines, heavy field block |
| 10 | `J_EAStorage.java` | 171 | battery physics, round-trip efficiency |

Total **2,550 lines**. All ten are in the **118-clean** provenance bucket (code token-identical to `_alp\Classes\Class.<name>.java` under the comment-verifier's provenance mode, re-measured today — 118 identical / 18 qualifier-rule / 2 different, the two being `J_AVGC_data` (declared) and `J_EAFuelVehicle` (changed by PR #22 this afternoon)).

Not claimed and deliberately avoided: `OL_*.java` (frozen enum literal order), `J_AVGC_data`, `J_AssetsMetaData`, `J_EAFuelVehicle`, everything in `energy.lux.loader` / `energy.lux.catalog` (Track F / G3 ground), and the 26 Agent classes.
- 13:4x — STRATEGIST launches **Track A phase 2**: EnergyCoop + GCNeighborhood + ConnectionOwner comments (102 of 118) + the AVGC Variables.xml unit (74 URLs + 95 descriptions, issue #11). EnergyModel (12) + GridConnection (4) DEFERRED to a G3-quiet window tonight — G3 owns those files now.
- 14:2x — STRATEGIST launches **G4-③** (GC filter/groups, seam-aware re U6) and **issue #6** (start-lux.bat, Monday demo vehicle). Screen ④ CompanyUI + ⑤ hub configurator queue behind G3's remaining units; Track F + A-phase-2-remainder (EnergyModel/GridConnection comments) + C full run = tonight's quiet-window slots.
- 15:0x — G3 COMPLETE (8/8 units, PRs 19/22/23/24/27/28/29/30 + 31). STRATEGIST launches **G4-④ CompanyUI** (new CompanyPanel files only, respects G4-③'s files) and **Track A phase 3** (EnergyModel + GridConnection comments, 16 — the G3-quiet window). Still reserved for tonight: Track F (after A-2 finishes — AVGC/HeadlessLoader overlap), C full run (exclusive), G4-⑤ hub configurator (Sunday or tonight if ④ lands early).
