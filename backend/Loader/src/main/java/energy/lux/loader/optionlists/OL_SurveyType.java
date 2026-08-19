package energy.lux.loader.optionlists;

/**
 * OL_SurveyType (Zero_Interface-Loader.alpx OptionList 1726584216682) — the survey-inload structure the loader
 * gates on in f_createCompanies (Functions.java:1991). BUSINESSPARK "Huidige situatie" = ZORM; Woonwijk = NONE.
 *
 * <p>DELIBERATE DIVERGENCE from the source OptionList: the third literal EXCEL (manual sheet) is DROPPED. Its
 * loader branch {@code f_createSurveyCompanies_Excel} was never ported, no project produces it, and nothing
 * reads the value from the database or over the wire — {@code ProjectSettings} sets it in code, ZORM or NONE. Add
 * it back together with the Excel branch if that inload path is ever ported.
 */
public enum OL_SurveyType {
    ZORM,
    NONE
}
