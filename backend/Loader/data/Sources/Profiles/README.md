# Profiles from the ETM

Scripts that add Energy Transition Model (ETM) profiles to `backend/Loader/data/db_profiles.xlsx`.
Each column's source is written to the workbook's Documentation sheets.

| Script | What it adds |
|---|---|
| `add_etm_columns.py` | Columns `ict_e_demand`, `house_e_demand_cooling` and `building_e_demand_cooling` in the `profiles_2023/2024/2025` sheets. Future ETM prices are only in `profiles_2012`, because they follow the 2012 weather and weekdays. |
| `build_profiles_2012.py` | Sheets `profiles_2012`, `profiles_2012_h` and `Documentation_2012`: every profile from the Netbeheer Nederland Koersvaste Middenweg scenario, which uses climate year 2012. |

Both download from the public ETM API (no token), only add what is not there yet, and leave the rest of
the workbook byte-for-byte the same.

```
pip install requests numpy pandas
python backend/Loader/data/Sources/Profiles/add_etm_columns.py
python backend/Loader/data/Sources/Profiles/build_profiles_2012.py
```
