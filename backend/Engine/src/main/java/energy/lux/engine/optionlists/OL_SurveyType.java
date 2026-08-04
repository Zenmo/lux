package energy.lux.engine.optionlists;

/**
 * OL_SurveyType (Zero_Interface-Loader.alpx OptionList 1726584216682) — the survey-inload structure the loader
 * switches on in f_createCompanies (Functions.java:1991): ZORM (Vallum/Zorm survey), EXCEL (manual sheet), or
 * NONE. BUSINESSPARK "Huidige situatie" = ZORM; Woonwijk = NONE.
 */
public enum OL_SurveyType {
    ZORM,
    EXCEL,
    NONE
}
