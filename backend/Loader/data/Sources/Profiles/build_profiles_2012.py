"""Add sheets profiles_2012 / profiles_2012_h to lux's db_profiles.xlsx: every profile from
the Netbeheer Nederland "Koersvaste Middenweg" (KM) ETM scenario, so weather, demand and
prices all follow the same weather year.

Weather year
------------
KM uses climate year 2012 for all weather-dependent profiles (NBNL disclaimer on the ETM
saved scenario: "All weather dependent profiles follow the climate pattern of the historic
climate year 2012", Pan European Climate Database). The 8760 hours are 1 Jan - 30 Dec 2012:
29 Feb is in, 31 Dec is not (KM temperature vs. KNMI De Bilt 2012 daily means: correlation
0.997 that way, 0.958 when 29 Feb is dropped instead). 1 Jan 2012 is a Sunday, the same
weekday calendar the ETM demand curves use.

Sources (ETM engine 2025-01, scenario 495 = KM 2025, the base year of the KM scenarios; the
weather is the same 2012 in every KM year, but KM's turbines get more full-load hours in later
years; this sheet uses the 2025 full-load hours)
------------------------------------------------------------------------------------------
- weather: the scenario's own uploaded curves (custom_curves/weather/*): air temperature,
  wind inland / coastal / offshore, solar PV. KM has one solar curve for every orientation, so the
  south and east-west columns the loader reads are both that curve.
- full-load hours of solar and wind: the ETM's own (nodes/<node>, technical.full_load_hours, KM 2025).
  The ETM weather curves are shapes (they sum to the year); the ETM multiplies them by capacity and
  full-load hours. Dividing a curve by its peak hour instead would assume that hour reaches the
  installed capacity, which overstated solar by about 48% and wind by about 11%.
- electricity demand: curves/merit_order.csv; heat: household_heat, buildings_heat;
  industry heat: network_gas + hydrogen (burner / final-demand nodes per subsector).
- prices: curves/electricity_price.csv of KM 2025 / 2030 / 2035 / 2040 / 2050 (495, 12102, 501, 504, 506).
- CO2 factor of imported electricity: the ETM has no hourly import mix for 2012, so this is a copy of the
  co2_factor_kg_per_kwh column of profiles_2023 / profiles_2023_h (NED, measured 2023), row by row. Both
  years start on a Sunday, so the weekdays match; from 1 March on the dates are one day apart.

Conventions: production per unit of installed capacity (the ETM shape times the ETM full-load
hours, so it sums to those hours and peaks below 1), demand divided by its annual sum, temperature in degC, prices in EUR/MWh. Quarter-hour sheet:
linear interpolation, the last hour held; prices held for the four quarters of the hour.
Cooling is a column of its own and is NOT inside house_e_demand_other / building_e_demand_other.
Industry electricity leaves out flexible load (p2h boilers, demand-side load shifting), which
ETM dispatches on price.

The workbook is changed by adding new sheet parts to the .xlsx zip; the other sheets stay
byte-for-byte the same. Run again, it replaces its own three sheets.

Usage:
    python build_profiles_2012.py              # backend/Loader/data/db_profiles.xlsx
    python build_profiles_2012.py <workbook>

Needs: requests, numpy, pandas.
"""

from __future__ import annotations

import io
import re
import sys
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from xml.sax.saxutils import escape

import numpy as np
import pandas as pd
import requests

ENGINE = "https://2025-01.engine.energytransitionmodel.com/api/v3/scenarios/{id}"
KM_PROFILES = 495
KM_PRICES = {2025: 495, 2030: 12102, 2035: 501, 2040: 504, 2050: 506}
SHEET, SHEET_H, DOC_SHEET = "profiles_2012", "profiles_2012_h", "Documentation_2012"
CO2_COLUMN, CO2_SHEET, CO2_SHEET_H = "co2_factor_kg_per_kwh", "profiles_2023", "profiles_2023_h"
THIS_FILE = "backend/Loader/data/Sources/Profiles/build_profiles_2012.py"
WORKBOOK = Path(__file__).resolve().parents[2] / "db_profiles.xlsx"
N = 8760

ICT = "industry_final_demand_for_other_ict_electricity.input (MW)"
INDUSTRY_OTHER_H = [  # (gas node, hydrogen node) per subsector
    ("industry_chemicals_fertilizers_burner_network_gas.input (MW)", "industry_chemicals_fertilizers_burner_hydrogen.input (MW)"),
    ("industry_chemicals_other_burner_network_gas.input (MW)", "industry_chemicals_other_burner_hydrogen.input (MW)"),
    ("industry_chemicals_refineries_burner_network_gas.input (MW)", "industry_chemicals_refineries_burner_hydrogen.input (MW)"),
    ("industry_final_demand_for_metal_aluminium_network_gas.input (MW)", "industry_final_demand_for_metal_aluminium_hydrogen.input (MW)"),
    ("industry_final_demand_for_metal_other_metals_network_gas.input (MW)", "industry_final_demand_for_metal_other_metals_hydrogen.input (MW)"),
    ("industry_final_demand_for_other_non_specified_network_gas.input (MW)", "industry_final_demand_for_other_non_specified_hydrogen.input (MW)"),
    ("industry_other_food_burner_network_gas.input (MW)", "industry_other_food_burner_hydrogen.input (MW)"),
    ("industry_other_paper_burner_network_gas.input (MW)", "industry_other_paper_burner_hydrogen.input (MW)"),
]


def get(url: str) -> str:
    r = requests.get(url, timeout=300)
    r.raise_for_status()
    return r.text


def curve_csv(sid: int, name: str) -> pd.DataFrame:
    df = pd.read_csv(io.StringIO(get(ENGINE.format(id=sid) + f"/curves/{name}.csv")))
    if len(df) != N:
        sys.exit(f"{name} of {sid}: {len(df)} rows, expected {N}")
    return df


def full_load_hours(node: str) -> float:
    """The full-load hours the ETM uses for this production node in the KM scenario (its future year, 2025)."""
    flh = requests.get(ENGINE.format(id=KM_PROFILES) + f"/nodes/{node}", timeout=300).json()["data"]["technical"]["full_load_hours"]["future"]
    if not flh or flh <= 0:
        sys.exit(f"{node}: no full-load hours in the KM scenario")
    return float(flh)


def custom_curve(key: str) -> np.ndarray:
    text = get(ENGINE.format(id=KM_PROFILES) + f"/custom_curves/{key}.csv")
    v = np.array([float(x.split(",")[-1]) for x in text.lstrip("﻿").splitlines() if x.strip()])
    if len(v) != N:
        sys.exit(f"custom curve {key}: {len(v)} values, expected {N}")
    return v


def cols(df: pd.DataFrame, names: list[str]) -> np.ndarray:
    missing = [c for c in names if c not in df.columns]
    if missing:
        sys.exit(f"missing ETM columns: {missing}")
    return df[names].sum(axis=1).to_numpy(dtype=float)


def starts(df: pd.DataFrame, prefix: str) -> list[str]:
    return [c for c in df.columns if c.startswith(prefix) and c.endswith(".input (MW)")]


def build() -> tuple[pd.DataFrame, list[tuple[str, str, str, str]]]:
    """Hourly columns (8760 rows) and Documentation rows (column, definition, convention, source)."""
    today = f"{datetime.now(timezone.utc):%Y-%m-%d}"
    src = f"ETM scenario {KM_PROFILES} (NBNL Koersvaste Middenweg 2025, engine 2025-01, retrieved {today})"
    mo = curve_csv(KM_PROFILES, "merit_order")
    hh = curve_csv(KM_PROFILES, "household_heat")
    bh = curve_csv(KM_PROFILES, "buildings_heat")
    gas = curve_csv(KM_PROFILES, "network_gas")
    h2 = curve_csv(KM_PROFILES, "hydrogen")

    ict = cols(mo, [ICT]).copy()
    if ict[0] == 0:  # ETM artifact in hour 0; take the same hour one week later
        ict[0] = ict[7 * 24]
    industry_e = [c for c in starts(mo, "industry_")
                  if not c.startswith("industry_steel_") and c != ICT
                  and "flexibility_p2h" not in c and "dsr_load_shifting" not in c]
    house_heat = [c for c in hh.columns if c.startswith("households_useful_demand_for_space_heating_") and c.endswith(".input.demand (MW)")]

    out: dict[str, np.ndarray] = {}
    doc: list[tuple[str, str, str, str]] = []
    acc = "Accumulative/interval-end"

    def add(name, values, how, definition, convention, source, hours=None):
        values = np.asarray(values, dtype=float)
        if how == "full_load_hours":
            values = values / values.sum() * hours
            if values.max() > 1:
                sys.exit(f"{name}: peak {values.max():.3f} above the installed capacity")
        elif how == "sum":
            if values.sum() <= 0:
                sys.exit(f"{name}: zero in the KM scenario")
            values = values / values.sum()
        out[name] = values
        doc.append((name, definition, convention, source))

    out["t_h"] = np.arange(N, dtype=float)
    doc.append(("t_h", "Hour of the year, 0 = 1 Jan 2012 00:00 (8760 h: 1 Jan - 30 Dec 2012, 29 Feb included).",
                "Interval-start", ""))
    add("ambientTemperature_degC", custom_curve("weather/air_temperature"), None,
        "Outdoor air temperature, climate year 2012 (degC).", "Interval-start",
        f"{src}: custom curve weather/air_temperature (PECD 2012)")
    solar = custom_curve("weather/solar_pv_profile_1")
    solar_hours = full_load_hours("energy_power_solar_pv_solar_radiation")
    for name in ("solar_e_prod_south35deg_normalized", "solar_e_prod_eastwest15deg_normalized"):
        add(name, solar, "full_load_hours",
            f"PV production per kWp, climate year 2012, {solar_hours:.0f} full-load hours. KM has one solar curve for all orientations, so south and east-west are the same.", acc,
            f"{src}: custom curve weather/solar_pv_profile_1 (PECD 2012) x full_load_hours of energy_power_solar_pv_solar_radiation", solar_hours)
    for name, key, node, where in (("wind_e_prod_normalized", "wind_inland_baseline", "energy_power_wind_turbine_inland", "onshore (inland)"),
                                   ("wind_e_prod_normalized_coastal", "wind_coastal_baseline", "energy_power_wind_turbine_coastal", "coastal"),
                                   ("wind_e_prod_normalized_offshore", "wind_offshore_baseline", "energy_power_wind_turbine_offshore", "offshore")):
        hours = full_load_hours(node)
        add(name, custom_curve(f"weather/{key}"), "full_load_hours",
            f"Wind production {where} per kW, climate year 2012, {hours:.0f} full-load hours.", acc,
            f"{src}: custom curve weather/{key} (PECD 2012) x full_load_hours of {node}", hours)

    house_e = starts(mo, "households_final_demand_for_appliances") + starts(mo, "households_lighting_")
    add("house_e_demand_other", cols(mo, house_e), "sum",
        "Normalized household electricity demand: appliances and lighting (no cooling).", acc,
        f"{src}: merit_order, sum of " + ", ".join(house_e))
    cooling_h = starts(mo, "households_cooling_")
    add("house_e_demand_cooling", cols(mo, cooling_h), "sum",
        "Normalized household electricity demand for cooling.", acc,
        f"{src}: merit_order, sum of " + ", ".join(cooling_h))
    add("house_h_demand_hot_water", cols(hh, ["households_useful_demand_for_hot_water_after_solar_heater.input.demand (MW)"]), "sum",
        "Normalized household heat demand for hot water.", acc,
        f"{src}: household_heat, households_useful_demand_for_hot_water_after_solar_heater.input.demand")
    add("house_h_demand_space_heating", cols(hh, house_heat), "sum",
        "Normalized household heat demand for space heating (all house types and building years).", acc,
        f"{src}: household_heat, sum of {len(house_heat)} households_useful_demand_for_space_heating_* columns")
    cooking = starts(mo, "households_cooker_")
    add("house_cooking_demand", cols(mo, cooking), "sum",
        "Normalized household electricity demand for cooking.", acc,
        f"{src}: merit_order, sum of " + ", ".join(cooking))
    building_e = starts(mo, "buildings_appliances") + starts(mo, "buildings_lighting_")
    add("building_e_demand_other", cols(mo, building_e), "sum",
        "Normalized building (services) electricity demand: appliances and lighting (no cooling).", acc,
        f"{src}: merit_order, sum of " + ", ".join(building_e))
    cooling_b = starts(mo, "buildings_cooling_")
    add("building_e_demand_cooling", cols(mo, cooling_b), "sum",
        "Normalized building (services) electricity demand for cooling.", acc,
        f"{src}: merit_order, sum of " + ", ".join(cooling_b))
    bheat = [c for c in bh.columns if c.startswith("buildings_useful_demand_for_space_heating_") and c.endswith(".input.demand (MW)")]
    add("building_h_demand", cols(bh, bheat), "sum",
        "Normalized building (services) heat demand for space heating.", acc,
        f"{src}: buildings_heat, sum of " + ", ".join(bheat))
    steel_e = starts(mo, "industry_steel_")
    add("industry_steel_e_demand", cols(mo, steel_e), "sum",
        "Normalized electricity demand profile for steel industry.", acc,
        f"{src}: merit_order, sum of {len(steel_e)} industry_steel_* columns")
    add("industry_steel_h_demand",
        cols(gas, ["industry_final_demand_for_metal_steel_network_gas.input (MW)"])
        + cols(h2, ["industry_final_demand_for_metal_steel_hydrogen.input (MW)"]), "sum",
        "Normalized heat demand profile for steel industry.", acc,
        f"{src}: network_gas + hydrogen, industry_final_demand_for_metal_steel")
    add("industry_other_e_demand", cols(mo, industry_e), "sum",
        "Normalized electricity demand profile for other industry (excl. steel, ICT and flexible load).", acc,
        f"{src}: merit_order, sum of {len(industry_e)} industry_* inputs excl. steel, ICT, flexibility_p2h, dsr_load_shifting")
    add("industry_other_h_demand",
        sum(cols(gas, [g]) + cols(h2, [h]) for g, h in INDUSTRY_OTHER_H), "sum",
        "Normalized heat demand profile for other industry (excl. steel).", acc,
        f"{src}: network_gas + hydrogen, 8 subsector burner / final-demand nodes")
    add("ict_e_demand", ict, "sum",
        "Normalized electricity demand profile for ICT / datacenters.", acc, f"{src}: merit_order, {ICT}")
    add("logistics_fleet_e_hgv", cols(mo, ["transport_truck_using_electricity.input (MW)"]), "sum",
        "Normalized electricity demand profile for logistics / HGV fleet (charging).", acc,
        f"{src}: merit_order, transport_truck_using_electricity")
    for year, sid in KM_PRICES.items():
        price = curve_csv(sid, "electricity_price")["Price (Euros)"].to_numpy(dtype=float)
        add(f"day_ahead_price_nbnl_km_{year}_eur_p_mwh", price, None,
            f"Electricity price (EUR/MWh), NBNL Koersvaste Middenweg {year} (ETM merit order), climate year 2012.",
            "Interval-start (hourly price held for each quarter)",
            f"ETM scenario {sid} (engine 2025-01, electricity_price, retrieved {today}), as published")
    return pd.DataFrame(out), doc


def to_quarter(df: pd.DataFrame) -> pd.DataFrame:
    t = np.arange(0, N, 0.25)
    out = {"t_h": t}
    for c in df.columns[1:]:
        v = df[c].to_numpy()
        out[c] = np.repeat(v, 4) if c.startswith("day_ahead_price") else np.interp(t, np.arange(N + 1), np.append(v, v[-1]))
    return pd.DataFrame(out)


def col_letter(n: int) -> str:
    s = ""
    while n:
        n, r = divmod(n - 1, 26)
        s = chr(65 + r) + s
    return s


def sheet_xml(header: list[str], rows) -> str:
    letters = [col_letter(i + 1) for i in range(len(header))]
    parts = ['<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n'
             '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" '
             'xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">',
             f'<dimension ref="A1:{letters[-1]}{len(rows) + 1}"/><sheetData>',
             '<row r="1">' + "".join(f'<c r="{L}1" t="inlineStr"><is><t>{escape(h)}</t></is></c>' for L, h in zip(letters, header)) + "</row>"]
    for i, row in enumerate(rows, start=2):
        cells = []
        for L, v in zip(letters, row):
            if isinstance(v, str):
                cells.append(f'<c r="{L}{i}" t="inlineStr"><is><t>{escape(v)}</t></is></c>')
            else:
                cells.append(f'<c r="{L}{i}"><v>{float(v)!r}</v></c>')
        parts.append(f'<row r="{i}">' + "".join(cells) + "</row>")
    parts.append("</sheetData></worksheet>")
    return "".join(parts)


def drop_sheets(wb: str, rels: str, ctypes: str, names: list[str]) -> tuple[str, str, str, set[str]]:
    """Takes sheets out of workbook.xml, its rels and the content types; returns the parts to leave out."""
    dropped = set()
    for name in names:
        m = re.search(rf'<sheet name="{re.escape(name)}" [^>]*r:id="(rId\d+)"[^>]*/>', wb)
        if not m:
            continue
        rel = re.search(rf'<Relationship Id="{m.group(1)}" [^>]*Target="([^"]+)"[^>]*/>', rels)
        part = "xl/" + rel.group(1)
        wb = wb.replace(m.group(0), "")
        rels = rels.replace(rel.group(0), "")
        ctypes = re.sub(rf'<Override PartName="/{re.escape(part)}"[^>]*/>', "", ctypes)
        dropped.add(part)
    return wb, rels, ctypes, dropped


def main() -> None:
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else WORKBOOK
    zin = zipfile.ZipFile(path)
    wb, rels, ctypes, dropped = drop_sheets(zin.read("xl/workbook.xml").decode(), zin.read("xl/_rels/workbook.xml.rels").decode(),
                                            zin.read("[Content_Types].xml").decode(), [SHEET, SHEET_H, DOC_SHEET])
    if dropped:
        print(f"Replacing {SHEET}, {SHEET_H} and {DOC_SHEET}.")

    hourly, doc = build()
    quarter = to_quarter(hourly)
    # CO2 factor: a copy of the 2023 column (quarter-hour and hourly as measured), placed before the prices.
    co2_q = pd.read_excel(path, sheet_name=CO2_SHEET, usecols=[CO2_COLUMN])[CO2_COLUMN].to_numpy(dtype=float)
    co2_h = pd.read_excel(path, sheet_name=CO2_SHEET_H, usecols=[CO2_COLUMN])[CO2_COLUMN].to_numpy(dtype=float)
    if len(co2_q) != len(quarter) or len(co2_h) != len(hourly):
        sys.exit(f"{CO2_COLUMN}: {len(co2_q)}/{len(co2_h)} values in {CO2_SHEET}, expected {len(quarter)}/{len(hourly)}")
    first_price = next(i for i, c in enumerate(hourly.columns) if c.startswith("day_ahead_price"))
    hourly.insert(first_price, CO2_COLUMN, co2_h)
    quarter.insert(first_price, CO2_COLUMN, co2_q)
    doc.insert(next(i for i, d in enumerate(doc) if d[0].startswith("day_ahead_price")),
               (CO2_COLUMN, "Grid CO2 emission factor of imported electricity (kgCO2 per kWh). There is no 2012 import mix: "
                "this is a copy of the measured 2023 values, row by row (1 Jan is a Sunday in both years, so weekdays match; "
                "from 1 March the dates are one day apart).", "Accumulative/interval-end",
                f"Copy of {CO2_SHEET} / {CO2_SHEET_H} {CO2_COLUMN} (NED dataportaal, https://ned.nl/nl/dataportaal/co2)"))
    for c in hourly.columns:
        print(f"  {c:42s} hourly sum {hourly[c].sum():14.4f}  min {hourly[c].min():10.4f}  max {hourly[c].max():10.4f}")

    new_sheets = [(SHEET, sheet_xml(list(quarter.columns), list(quarter.itertuples(index=False, name=None)))),
                  (SHEET_H, sheet_xml(list(hourly.columns), list(hourly.itertuples(index=False, name=None)))),
                  (DOC_SHEET, sheet_xml(["Profile", "Definition", "Convention", "File", "Source"],
                                        [(n, d, c, THIS_FILE, s) for n, d, c, s in doc]))]

    app = zin.read("docProps/app.xml").decode()
    next_file = max(int(x) for x in re.findall(r"worksheets/sheet(\d+)\.xml", rels)) + 1
    next_rid = max(int(x) for x in re.findall(r'Id="rId(\d+)"', rels)) + 1
    next_sid = max(int(x) for x in re.findall(r'sheetId="(\d+)"', wb)) + 1
    added_parts, tags = {}, {}
    for k, (name, xml) in enumerate(new_sheets):
        part = f"xl/worksheets/sheet{next_file + k}.xml"
        rid = f"rId{next_rid + k}"
        added_parts[part] = xml
        tags[name] = f'<sheet name="{name}" sheetId="{next_sid + k}" r:id="{rid}"/>'
        rels = rels.replace("</Relationships>",
                            f'<Relationship Id="{rid}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" '
                            f'Target="worksheets/sheet{next_file + k}.xml"/></Relationships>')
        ctypes = ctypes.replace("</Types>",
                                f'<Override PartName="/{part}" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>')
    # New sheets right after profiles_2023_h; the documentation sheet after Documentation.
    def insert_after(xml: str, sheet: str, new: str) -> str:
        m = re.search(rf'<sheet name="{sheet}" [^>]*/>', xml)
        return xml[:m.end()] + new + xml[m.end():] if m else xml.replace("</sheets>", new + "</sheets>")

    wb = insert_after(wb, "profiles_2023_h", tags[SHEET] + tags[SHEET_H])
    wb = insert_after(wb, "Documentation", tags[DOC_SHEET])
    # docProps/app.xml: sheet count and titles, in the same order as workbook.xml
    names = re.findall(r'<sheet name="([^"]+)"', wb)
    app = re.sub(r"(<vt:lpstr>Worksheets</vt:lpstr></vt:variant><vt:variant><vt:i4>)\d+", lambda m: m.group(1) + str(len(names)), app)
    app = re.sub(r'<TitlesOfParts><vt:vector size="\d+" baseType="lpstr">.*?</vt:vector></TitlesOfParts>',
                 lambda m: f'<TitlesOfParts><vt:vector size="{len(names)}" baseType="lpstr">'
                           + "".join(f"<vt:lpstr>{escape(n)}</vt:lpstr>" for n in names) + "</vt:vector></TitlesOfParts>", app, flags=re.S)
    changed = {"xl/workbook.xml": wb, "xl/_rels/workbook.xml.rels": rels, "[Content_Types].xml": ctypes, "docProps/app.xml": app}

    tmp = path.with_suffix(".tmp.xlsx")
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            if item.filename in dropped:
                continue
            data = changed[item.filename].encode() if item.filename in changed else zin.read(item.filename)
            zout.writestr(item, data, compress_type=zipfile.ZIP_DEFLATED)
        for part, xml in added_parts.items():
            zout.writestr(part, xml.encode(), compress_type=zipfile.ZIP_DEFLATED)
    zin.close()
    tmp.replace(path)
    print(f"Written: {path} (+ {SHEET}, {SHEET_H}, {DOC_SHEET})")


if __name__ == "__main__":
    main()
