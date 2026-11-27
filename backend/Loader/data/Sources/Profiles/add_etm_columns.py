"""Add ETM profiles as extra columns to the profiles_2023/2024/2025 sheets of db_profiles.xlsx.

New columns, appended after the last column of every profiles_* sheet:

ict_e_demand
    ICT / data centres: `industry_final_demand_for_other_ict_electricity.input (MW)`
    from ETM `electricity_profiles`. Normalised to an annual sum of 1.
house_e_demand_cooling
    Household cooling: the sum of the `households_cooling_*` electricity curves
    (air conditioning and heat pumps; all have the same shape). Fixed ETM curve,
    so it follows ETM's weather, not the sheet's own ambientTemperature_degC.
    Normalised to an annual sum of 1.
building_e_demand_cooling
    Services cooling: the sum of the `buildings_cooling_*` electricity curves, as above.
day_ahead_price_nbnl_km_<year>_eur_p_mwh  (2025, 2030, 2035, 2040, 2050)
    ETM `electricity_price` of the published Netbeheer Nederland "Koersvaste
    Middenweg" scenarios on the pinned 2025-01 engine, exactly as published (with
    their own weather curves; not re-run on another weather year). Absolute EUR/MWh,
    like day_ahead_price_eur_p_mwh.

Calendar and resolution: ETM curves are laid on the weekdays of 2023 and shifted by whole days for other years (2024 +1,
2025 +3; the 366-day sheet gets 366 days). Quarter-hour sheets: demand profiles are
interpolated linearly (sum ~4, like the other quarter-hour demand columns); prices
are held for the four quarters of the hour, like day_ahead_price_eur_p_mwh.

The workbook is changed by appending cells to the sheet XML, so everything else in
the file (other columns, formatting) stays byte-for-byte the same. A column that is
already there is left alone.

Usage:
    python add_etm_columns.py              # backend/Loader/data/db_profiles.xlsx
    python add_etm_columns.py <workbook>

Needs: requests, numpy, pandas.
"""

from __future__ import annotations

import io
import re
import sys
import zipfile
from datetime import date, datetime, timezone
from pathlib import Path
from xml.sax.saxutils import escape

import numpy as np
import pandas as pd
import requests

# sheet -> (calendar year, number of days, quarter-hour?)
SHEETS = {
    "profiles_2023_h":          (2023, 365, False),
    "profiles_2023":            (2023, 365, True),
    "profiles_2024_h":          (2024, 365, False),
    "profiles_2024":            (2024, 365, True),
    "profiles_2024_366_days_h": (2024, 366, False),
    "profiles_2024_366_days":   (2024, 366, True),
    "profiles_2025_h":          (2025, 365, False),
    "profiles_2025":            (2025, 365, True),
}
ETM_CALENDAR_YEAR = 2023  # the ETM curves follow the weekdays of 2023 (1 Jan = Sunday)


def day_offset(year: int) -> int:
    """Days to add to a target day to land on the same weekday in the ETM year."""
    return (date(year, 1, 1).weekday() - date(ETM_CALENDAR_YEAR, 1, 1).weekday()) % 7


def for_year(curve: np.ndarray, year: int, days: int) -> np.ndarray:
    """Hourly profile (annual sum 1) for a calendar year, weekdays aligned."""
    k = day_offset(year)
    by_day = curve.reshape(365, 24)
    out = np.concatenate([by_day[(i + k) % 365] for i in range(days)])
    return out / out.sum()


def to_quarter(hourly: np.ndarray) -> np.ndarray:
    """Quarter-hour values by linear interpolation, the last hour held."""
    t = np.arange(0, len(hourly), 0.25)
    return np.interp(t, np.arange(len(hourly) + 1), np.append(hourly, hourly[-1]))


PROFILES_SCENARIO = 1451042  # Drechtsteden 2023 present-day (ES18_drechtsteden), as for the industry columns
PROFILES_URL = "https://engine.energytransitionmodel.com/api/v3/scenarios/{id}/curves/electricity_profiles.csv"
PRICE_URL = "https://2025-01.engine.energytransitionmodel.com/api/v3/scenarios/{id}/curves/electricity_price.csv"
KM_SCENARIOS = {2025: 495, 2030: 12102, 2035: 501, 2040: 504, 2050: 506}  # NBNL Koersvaste Middenweg, ETM engine 2025-01
ICT_COL = "industry_final_demand_for_other_ict_electricity.input (MW)"
THIS_FILE = "backend/Loader/data/Sources/Profiles/add_etm_columns.py"
WORKBOOK = Path(__file__).resolve().parents[2] / "db_profiles.xlsx"


def get_csv(url: str) -> pd.DataFrame:
    r = requests.get(url, timeout=300)
    r.raise_for_status()
    df = pd.read_csv(io.StringIO(r.text))
    if len(df) != 8760:
        sys.exit(f"{url}: expected 8760 hours, got {len(df)}")
    return df


def fetch() -> list[tuple[str, np.ndarray, str, str, str]]:
    """(column, hourly ETM curve, kind, definition, source) per new column."""
    today = f"{datetime.now(timezone.utc):%Y-%m-%d}"
    shift = "weekdays aligned per calendar year (2024 +1 day, 2025 +3 days)"
    df = get_csv(PROFILES_URL.format(id=PROFILES_SCENARIO))
    ict = df[ICT_COL].to_numpy(dtype=float).copy()
    if ict[0] == 0:  # ETM artifact: hour 0 is 0; take the same hour one week later
        ict[0] = ict[7 * 24]
    cooling_cols = [c for c in df.columns if c.startswith("households_cooling_") and c.endswith(".input (MW)")]
    cooling = df[cooling_cols].sum(axis=1).to_numpy(dtype=float)
    cooling_b_cols = [c for c in df.columns if c.startswith("buildings_cooling_") and c.endswith(".input (MW)")]
    cooling_b = df[cooling_b_cols].sum(axis=1).to_numpy(dtype=float)
    out = [
        ("ict_e_demand", ict, "demand",
         "Normalized electricity demand profile for ICT / datacenters.",
         f"ETM scenario {PROFILES_SCENARIO} (electricity_profiles, retrieved {today}): {ICT_COL}; {shift}"),
        ("house_e_demand_cooling", cooling, "demand",
         "Normalized household electricity demand profile for cooling (air conditioning and heat pumps). "
         "Fixed ETM curve: follows ETM's weather, not ambientTemperature_degC of this sheet.",
         f"ETM scenario {PROFILES_SCENARIO} (electricity_profiles, retrieved {today}): sum of "
         + ", ".join(cooling_cols) + f"; {shift}"),
        ("building_e_demand_cooling", cooling_b, "demand",
         "Normalized building (services) electricity demand profile for cooling. "
         "Fixed ETM curve: follows ETM's weather, not ambientTemperature_degC of this sheet.",
         f"ETM scenario {PROFILES_SCENARIO} (electricity_profiles, retrieved {today}): sum of "
         + ", ".join(cooling_b_cols) + f"; {shift}"),
    ]
    for year, sid in KM_SCENARIOS.items():
        price = get_csv(PRICE_URL.format(id=sid))["Price (Euros)"].to_numpy(dtype=float)
        out.append((f"day_ahead_price_nbnl_km_{year}_eur_p_mwh", price, "price",
                    f"Electricity price (EUR/MWh) per hour in the Netbeheer Nederland scenario "
                    f"Koersvaste Middenweg {year} (ETM merit order).",
                    f"ETM scenario {sid} on engine 2025-01 (electricity_price, retrieved {today}), "
                    f"as published; {shift}"))
    return out


def values_for(curve: np.ndarray, kind: str, year: int, days: int, quarter: bool) -> np.ndarray:
    if kind == "demand":
        hourly = for_year(curve, year, days)
        return to_quarter(hourly) if quarter else hourly
    k = day_offset(year)
    by_day = curve.reshape(365, 24)
    hourly = np.concatenate([by_day[(i + k) % 365] for i in range(days)])
    return np.repeat(hourly, 4) if quarter else hourly


def col_letter(n: int) -> str:
    s = ""
    while n:
        n, r = divmod(n - 1, 26)
        s = chr(65 + r) + s
    return s


def inline(ref: str, text: str) -> str:
    return f'<c r="{ref}" t="inlineStr"><is><t>{escape(text)}</t></is></c>'


def add_columns(xml: str, columns: list[tuple[str, np.ndarray]], first_col: int) -> str:
    """Append the columns to every row with data, starting at column number first_col."""
    letters = [col_letter(first_col + i) for i in range(len(columns))]
    last = first_col + len(columns) - 1
    written = [0]

    def row(m: re.Match) -> str:
        r, attrs, body = int(m.group(1)), m.group(2), m.group(3)
        attrs = re.sub(r'spans="1:\d+"', f'spans="1:{last}"', attrs)
        if r == 1:
            cells = "".join(inline(f"{L}1", name) for L, (name, _) in zip(letters, columns))
        else:
            i = r - 2
            if i >= len(columns[0][1]):
                return m.group(0)
            cells = "".join(f'<c r="{L}{r}"><v>{float(v[i])!r}</v></c>' for L, (_, v) in zip(letters, columns))
            written[0] += 1
        return f'<row r="{r}"{attrs}>{body}{cells}</row>'

    xml = re.sub(r'<row r="(\d+)"([^>]*)>(.*?)</row>', row, xml, flags=re.S)
    if written[0] != len(columns[0][1]):
        sys.exit(f"wrote {written[0]} rows, expected {len(columns[0][1])}")
    return re.sub(r'<dimension ref="A1:[A-Z]+(\d+)"/>', lambda m: f'<dimension ref="A1:{letters[-1]}{m.group(1)}"/>', xml)


def header(xml: str, shared: list[str]) -> list[str]:
    first = re.search(r'<row r="1"[^>]*>(.*?)</row>', xml, flags=re.S).group(1)
    names = []
    for attrs, inner in re.findall(r'<c ([^>]*?)(?:/>|>(.*?)</c>)', first, flags=re.S):
        if 't="s"' in attrs:
            names.append(shared[int(re.search(r"<v>(\d+)</v>", inner).group(1))])
        else:
            names.append(re.sub(r"<[^>]+>", "", inner or ""))
    return names


def main() -> None:
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else WORKBOOK
    new = fetch()
    zin = zipfile.ZipFile(path)
    wb = zin.read("xl/workbook.xml").decode()
    rels = zin.read("xl/_rels/workbook.xml.rels").decode()
    sst = zin.read("xl/sharedStrings.xml").decode() if "xl/sharedStrings.xml" in zin.namelist() else ""
    shared = [re.sub(r"<[^>]+>", "", si) for si in re.findall(r"<si>(.*?)</si>", sst, flags=re.S)]
    files = {name: "xl/" + re.search(rf'Id="{rid}" Target="([^"]+)"', rels).group(1)
             for name, rid in re.findall(r'<sheet name="([^"]+)" sheetId="\d+" r:id="(rId\d+)"/>', wb)}

    changed, added = {}, []
    for sheet, (year, days, quarter) in SHEETS.items():
        xml = zin.read(files[sheet]).decode()
        have = header(xml, shared)
        todo = [(name, values_for(curve, kind, year, days, quarter)) for name, curve, kind, *_ in new if name not in have]
        if not todo:
            continue
        changed[files[sheet]] = add_columns(xml, todo, len(have) + 1)
        added += [name for name, _ in todo]
        print(f"{sheet}: + " + ", ".join(f"{n} (sum {v.sum():.4f})" for n, v in todo))

    doc = zin.read(files["Documentation"]).decode()
    documented = set(re.findall(r'<c r="A\d+"[^>]*>(?:<is><t>|<v>)([^<]*)', doc))
    documented |= {shared[int(i)] for i in re.findall(r'<c r="A\d+"[^>]*t="s"[^>]*><v>(\d+)</v>', doc)}
    rows = ""
    r = max(int(x) for x in re.findall(r'<row r="(\d+)"', doc))
    for name, _, _, definition, source in new:
        if name in documented or name not in added:
            continue
        r += 1
        rows += f'<row r="{r}" spans="1:5">' + "".join(
            inline(f"{col_letter(i + 1)}{r}", t) for i, t in
            enumerate([name, definition, "Interval-start (hourly price held for each quarter)" if "price" in name else "Accumulative/interval-end", THIS_FILE, source])) + "</row>"
    if rows:
        doc = doc.replace("</sheetData>", rows + "</sheetData>")
        doc = re.sub(r'<dimension ref="A1:E\d+"/>', f'<dimension ref="A1:E{r}"/>', doc)
        changed[files["Documentation"]] = doc

    if not changed:
        print("Nothing to add.")
        return
    tmp = path.with_suffix(".tmp.xlsx")
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            data = changed[item.filename].encode() if item.filename in changed else zin.read(item.filename)
            zout.writestr(item, data, compress_type=zipfile.ZIP_DEFLATED)
    zin.close()
    tmp.replace(path)
    print(f"Written: {path}")


if __name__ == "__main__":
    main()
