# Port completeness register

*Status: stub — produced Sunday during the marathon (Q1 deliverable). Index: [[Plans]] · Plan: [[Marathon 25-26 July and week plan]]*

The thorough list Auke asked for in round 1: everything still missing before the port counts as complete — the acknowledgement that identical calculations were only step one.

**First measured entry (K1 research, 25 Jul):** lux2's `SliderCatalog` carries **29 slider rows vs lux-refactor's 38** — nine sliders unported: company heat-pump / hybrid / gas-burner / e-boiler / district-heating / custom-heating, `company_spread_charging`, household HT + LT district heating. Evidence in [[Kotlin middleware - Track K research]] §9.


**Second measured entry (Track A census, 25 Jul, PR #26):** the "Claude removed comments" claim is now precisely bounded — the 135 ported Classes lost **zero** comments; the loss sits in the agents: **118 authored comments on five live agents** (EnergyCoop 54, GCNeighborhood 26, ConnectionOwner 22, EnergyModel 12, GridConnection 4 — being restored as Track A phase 2), plus **208 comments on agents never really ported** (GCIndustry at 1% of original token count, EnergyDataViewer 1%, GCDistrictHeating 10%, UI_EnergyAsset 4%) and **13 Class originals with no lux2 twin** (5 mixins, J_FlowsMapEnumMap, 6 J_HeatingManagement* variants — referenced nowhere in backend\, unported not stripped). Instrument: `tools\comment_census.py`.

Will be synthesized from the measured gaps in the lux-refactor docs study, each line marked **done / partial / missing** with evidence: the ~37 unported loader functions in 7 subsystems, the 6 blocked engine modules (tariffs, taxes, CAPEX/OPEX, CO2 factors, EnergyCoop), 162 of 213 UI controls, missing goldens (3 BP-future scenarios), sessions/auth/deploy, the Excel ingest path (0 lines), project modularity (~50 scenario literals in 17 files), and whatever the marathon itself surfaces. Doubles as the backbone for the 14-issue disposition table and the week-after backlog.
