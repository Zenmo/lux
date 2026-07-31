package energy.lux.Loader;

import energy.lux.Engine.OptionLists.OL_GridOperator;
import energy.lux.Engine.OptionLists.OL_SurveyType;

/**
 * PHASE 2: the project/experiment configuration the AnyLogic Simulation experiment supplies to the loader,
 * synthesized headless (recon: project-scenario). Two demos are modelled:
 *
 * <ul>
 *   <li><b>BUSINESSPARK</b> (Demo_Bedrijventerrein "Huidige situatie"): project_type=BUSINESSPARK,
 *       survey_type=ZORM, grid_operator=ENEXIS, hasCongestionPricing=false, energy_coop/energy_supplier=null,
 *       timeStep=0.25 h, year 2025 (0..8760 h), summer week 18 / winter week 49, subscopesToSimulate empty
 *       (full model), reloadDatabase=false.</li>
 *   <li><b>RESIDENTIAL</b> (Demo_Woonwijk "Huidige situatie", LUX_Demo_Woonwijk.alp Main params):
 *       project_type=RESIDENTIAL, <b>survey_type=NONE</b> (so f_createCompanies goes straight to generic —
 *       no ZORM branch, the D7 concern that hangs over BUSINESSPARK does NOT apply here),
 *       grid_operator=LIANDER, hasCongestionPricing=false, p_userNBHAccessType=FULL,
 *       total_electricity_consumption_companies_kWh_p_yr=280000.0. The year/timestep/week are not overridden
 *       in the Woonwijk Main agent — they come from the shared loader/experiment config (same as BUSINESSPARK:
 *       0.25 h step, full non-leap 2025, 0..8760 h). The summer/winter week only slice the UI week-charts and
 *       do NOT affect the full-year balance, so inheriting 18/49 is balance-neutral.</li>
 * </ul>
 *
 * <p>{@code residential} selects the project-specific building split ({@link ZeroDatabase#setBuilding_data}):
 * BUSINESSPARK does a 2-way company/remaining split (company iff non-woonfunctie AND area&gt;150) and never
 * fills the house collection; RESIDENTIAL does the 3-way split by {@code woonfunctie} with NO area threshold
 * (LUX_Demo_Woonwijk.alp f_setBuilding_data) and fills {@code c_houseBuilding_data}.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public record ProjectConfig(
        String projectName,
        OL_GridOperator gridOperator,
        boolean hasCongestionPricing,
        int startYear,
        double timeStep_h,
        double runStartTime_h,
        double runEndTime_h,
        int summerWeekNumber,
        int winterWeekNumber,
        boolean residential) {

    /**
     * project_data.survey_type() (Functions.java:1991) — DERIVED from {@code residential} rather than stored as a
     * record component (keeps the canonical constructor + both factory callers untouched; reality deviation from
     * the port plan's "add survey_type field"). BUSINESSPARK (Demo_Bedrijventerrein) = ZORM, Woonwijk = NONE,
     * matching this record's own javadoc. EXCEL is unused by both demos.
     */
    public OL_SurveyType survey_type() {
        return residential ? OL_SurveyType.NONE : OL_SurveyType.ZORM;
    }

    /** BUSINESSPARK (Demo_Bedrijventerrein) defaults. */
    public static ProjectConfig businesspark() {
        return new ProjectConfig("Demo_Bedrijventerrein", OL_GridOperator.ENEXIS, false,
                2025, 0.25, 0.0, 8760.0, 18, 49, false);
    }

    /** RESIDENTIAL (Demo_Woonwijk) defaults (LUX_Demo_Woonwijk.alp Main params). */
    public static ProjectConfig woonwijk() {
        return new ProjectConfig("Demo_Woonwijk", OL_GridOperator.LIANDER, false,
                2025, 0.25, 0.0, 8760.0, 18, 49, true);
    }
}
