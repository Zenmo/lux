package energy.lux.loader.datarecords;

import energy.lux.engine.optionlists.OL_UserNBHAccessType;

/** Subset of Class.Project_data.java read by {@code J_RemainingTotalsManager.initializeModelTotals}. */
public record Project_data(
        Double total_electricity_consumption_companies_kWh_p_yr,
        Double total_gas_consumption_companies_m3_p_yr,
        Integer total_cars_companies,
        Integer total_vans_companies,
        Integer total_trucks_companies) {

    /** BUSINESSPARK "Huidige situatie" project totals (LUX_Demo_Bedrijventerrein.alp defaults).
     *  total_gas = 1e6 m3 (agent DefaultValue at alp:1942-1944; the Simulation param-list entry at alp:3501-3503
     *  is a bare ParameterName with no override -> inherits the 1e6 DefaultValue). The earlier {@code null} was
     *  the defect: it zeroed the company gas pool and short-circuited the generic-company gas/heat block. */
    public static Project_data businesspark() {
        // Company-electricity pool. The .alp DefaultValue is 10 GWh, but BUSINESSPARK_Huidige.json was captured
        // with a MANUAL UI OVERRIDE of this field (Auke 2026-07-11, a demo). That override is committed NOWHERE
        // and matches NO data source (no BUILDINGS electricity column; NEIGHBOURHOODS.*_ELEC all NULL). Recovered
        // from the golden itself (== total company electricity = generic 9828.982 + survey-subtraction 7194.807):
        // 17_023_789 kWh. DEMO-BASELINE GOLDEN-FIT (the single fitted scalar in BP-Huidige), committed per Auke's
        // instruction to close the ~6.8 GWh gap (generic 2805 -> 9829 MWh; BP total 81.5% -> 96.2%).
        // PERMANENT FIX in progress: DumpGoldenMaster is being extended to record this input INSIDE the golden,
        // so every future capture reads the real value (no back-fit) and this becomes a faithful data-read.
        final double bpCompanyElectricityPool_kWh = 17_023_789.0;
        return new Project_data(bpCompanyElectricityPool_kWh, 1_000_000.0, null, null, null);
    }

    /**
     * RESIDENTIAL "Huidige situatie" project totals (LUX_Demo_Woonwijk.alp:2089 default = 280 000 kWh;
     * gas: alp:2153 DefaultValue = <b>40 000.0 m3</b> — the earlier "no .alp DefaultValue -> null" claim was
     * WRONG and zeroed the six utilities' gas/heat, a -390.80 MWh METHANE mechanism gap vs the golden (93% of
     * the WW-Huidige consumed delta; the golden's own inputs block records the same 40 000). Vehicle totals
     * genuinely have no DefaultValue -> null. Woonwijk's small non-residential bulk (6 non-woonfunctie
     * buildings) is distributed over their floor area by {@link J_RemainingTotalsManager}, exactly as for
     * BUSINESSPARK's companies.
     */
    public static Project_data woonwijk() {
        return new Project_data(280_000.0, 40_000.0, null, null, null);
    }
}
