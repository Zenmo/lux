package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.List;
import java.util.Set;

public class MunicipalityRowParser implements CsvRowParser<J_Municipality> {

	private static final String[] SECTOR_CODES = {"a", "bf", "gi", "hj", "kl", "mn", "oq", "ru"};

    private int iCode, iName, iLat, iLon;
    private int iProvince, iProvinceCode, iResRegio, iResRegioCode;

    private int iPvDak, iPvLbg4, iPvLbg10, iPvLbg100, iPvWater, iPvTotTJ, iPvTotGWh, iPvKans;
    private int iWindLandN, iWindLandTJ, iWindWaterN, iWindWaterTJ, iWindTotTJ, iWindTotGWh, iWindKW;
    private int[] iElecSector = new int[SECTOR_CODES.length];
    private int[] iGasSector  = new int[SECTOR_CODES.length];
    private int iElecTotaal, iGasTotaal, iElecEenheid, iGasEenheid;
    private int iBestelTotaal, iVrachtTotaal;

    private int rowIndex = 0; // wordt de 'iterator'/ID in de constructor

    @Override
    public void initColumns(String[] h) {
        iCode         = CsvUtils.col(h, "gemeentecode");
        iName         = CsvUtils.col(h, "gemeentenaam");
        iLat          = CsvUtils.col(h, "latitude");
        iLon          = CsvUtils.col(h, "longitude");
        iProvince     = CsvUtils.col(h, "province");
        iProvinceCode = CsvUtils.col(h, "provinciecode");
        iResRegio     = CsvUtils.col(h, "res_regio");
        iResRegioCode = CsvUtils.col(h, "res_regiocode");

        // PV-potentie (pv_potentie_bron / pv_potentie_bron_url bewust niet gelezen)
        iPvDak    = CsvUtils.col(h, "pv_potentie_dak_tj");
        iPvLbg4   = CsvUtils.col(h, "pv_potentie_veld_lbg4_tj");
        iPvLbg10  = CsvUtils.col(h, "pv_potentie_veld_lbg10_tj");
        iPvLbg100 = CsvUtils.col(h, "pv_potentie_veld_lbg100_tj");
        iPvWater  = CsvUtils.col(h, "pv_potentie_water_tj");
        iPvTotTJ  = CsvUtils.col(h, "pv_potentie_totaal_tj");
        iPvTotGWh = CsvUtils.col(h, "pv_potentie_totaal_gwh");
        iPvKans   = CsvUtils.col(h, "pv_kans2030");

        // Wind-potentie (wind_potentie_bron / wind_potentie_bron_url bewust niet gelezen)
        iWindLandN   = CsvUtils.col(h, "wind_potentie_land_aantal");
        iWindLandTJ  = CsvUtils.col(h, "wind_potentie_land_tj");
        iWindWaterN  = CsvUtils.col(h, "wind_potentie_water_aantal");
        iWindWaterTJ = CsvUtils.col(h, "wind_potentie_water_tj");
        iWindTotTJ   = CsvUtils.col(h, "wind_potentie_totaal_tj");
        iWindTotGWh  = CsvUtils.col(h, "wind_potentie_totaal_gwh");
        iWindKW      = CsvUtils.col(h, "wind_vermogen_per_turbine_kw");

        // Sectorale elektriciteit/aardgas (energie_bron / energie_bron_url bewust niet
        // gelezen). Kolomnamen dragen een eenheid-suffix die per run kan verschillen
        // (CBS vs. Klimaatmonitor), dus deze worden op prefix gezocht, niet exacte naam.
        for (int i = 0; i < SECTOR_CODES.length; i++) {
            iElecSector[i] = colPrefix(h, "elec_verbruik_" + SECTOR_CODES[i] + "_");
            iGasSector[i]  = colPrefix(h, "gas_verbruik_"  + SECTOR_CODES[i] + "_");
        }
        iElecTotaal  = colPrefix(h, "elec_verbruik_totaal_");
        iGasTotaal   = colPrefix(h, "gas_verbruik_totaal_");
        iElecEenheid = CsvUtils.col(h, "elec_eenheid");
        iGasEenheid  = CsvUtils.col(h, "gas_eenheid");

        // Bedrijfswagens-schatting (make_bedrijfswagens_csv.py), opgeteld naar
        // gemeenteniveau door make_gemeenten_potentie_csv.py's
        // laad_bedrijfswagens_gemeente() — een letterlijke som van de buurt-schattingen
        // van deze gemeente, dus rechtstreeks te vergelijken met
        // sum(J_Neighborhood.getNbOfVansTotal()/getNbOfTrucksTotal()) over
        // getNeighborhoods() van deze gemeente.
        iBestelTotaal = CsvUtils.col(h, "bestelautos_totaal");
        iVrachtTotaal = CsvUtils.col(h, "vrachtautos_totaal");
    }

    /**
     * 0-based index of the first header column starting with prefix (case-insensitive).
     * Local helper (not part of CsvUtils) for the sector elec/gas columns, whose
     * exact name carries a unit suffix that depends on which upstream source
     * produced the CSV. Returns -1 if no column starts with prefix.
     */
    private static int colPrefix(String[] h, String prefix) {
        for (int i = 0; i < h.length; i++) {
            if (h[i].trim().toLowerCase().startsWith(prefix.toLowerCase())) return i;
        }
        return -1;
    }

    /** Raw string at index; returns empty string for out-of-bounds, blank, or "n.a.". */
    private static String getString(String[] c, int idx) {
        if (idx < 0 || idx >= c.length) return "";
        String s = c[idx].trim();
        return s.equals("n.a.") ? "" : s;
    }

    @Override
    public String extractBuurtcode(String[] row) {
        return null; // niet van toepassing; filtering loopt via passesGmFilter hieronder
    }

    // Every column read via a literal CsvUtils.col(h, "...") call above. Excludes the
    // colPrefix()-based sector elec_verbruik_*/gas_verbruik_* columns (unit suffix
    // varies by source, so there's no one fixed literal name to check).
    private static final String[] REQUIRED_COLUMNS = {
        "gemeentecode", "gemeentenaam", "latitude", "longitude",
        "province", "provinciecode", "res_regio", "res_regiocode",
        "pv_potentie_dak_tj", "pv_potentie_veld_lbg4_tj", "pv_potentie_veld_lbg10_tj",
        "pv_potentie_veld_lbg100_tj", "pv_potentie_water_tj", "pv_potentie_totaal_tj",
        "pv_potentie_totaal_gwh", "pv_kans2030",
        "wind_potentie_land_aantal", "wind_potentie_land_tj", "wind_potentie_water_aantal",
        "wind_potentie_water_tj", "wind_potentie_totaal_tj", "wind_potentie_totaal_gwh",
        "wind_vermogen_per_turbine_kw",
        "elec_eenheid", "gas_eenheid",
        "bestelautos_totaal", "vrachtautos_totaal",
    };

    @Override
    public String[] requiredColumns() {
        return REQUIRED_COLUMNS;
    }

    @Override
    public boolean passesGmFilter(String[] row, Set<String> gmFilter) {
        if (gmFilter == null) return true;
        if (iCode < 0 || iCode >= row.length) return false;
        String gemeentecode = row[iCode].trim();
        String digits = gemeentecode.replaceAll("[^0-9]", "");
        if (digits.length() < 4) return false;
        return gmFilter.contains(digits.substring(0, 4));
    }

    @Override
    public J_Municipality parseRow(String[] c) {
        String municipalityCode = c[iCode].trim();
        String municipalityName = c[iName].trim();
        String province         = c[iProvince].trim();
        String provinceCode     = c[iProvinceCode].trim();
        String resRegion        = c[iResRegio].trim();
        String resRegionCode    = c[iResRegioCode].trim();
        double latitude  = CsvUtils.asDouble(c, iLat);
        double longitude = CsvUtils.asDouble(c, iLon);

        rowIndex++;

        // mapScale, neighborhoods, c_ETMScenarioInput: blijven zoals de constructor
        // ze zelf initialiseert (mapScale=50000, lege lijsten) — niet uit CSV gevuld.
        J_Municipality.Builder builder = J_Municipality.builder()
                .municipalityCode(municipalityCode)
                .municipalityName(municipalityName)
                .province(province)
                .provinceCode(provinceCode)
                .RESRegion(resRegion)
                .RESRegionCode(resRegionCode)
                .longitude(longitude)
                .latitude(latitude)
                .id(rowIndex)
                .pvPotentieDakTJ(CsvUtils.asDouble(c, iPvDak))
                .pvPotentieVeldLbg4TJ(CsvUtils.asDouble(c, iPvLbg4))
                .pvPotentieVeldLbg10TJ(CsvUtils.asDouble(c, iPvLbg10))
                .pvPotentieVeldLbg100TJ(CsvUtils.asDouble(c, iPvLbg100))
                .pvPotentieWaterTJ(CsvUtils.asDouble(c, iPvWater))
                .pvPotentieTotaalTJ(CsvUtils.asDouble(c, iPvTotTJ))
                .pvPotentieTotaalGWh(CsvUtils.asDouble(c, iPvTotGWh))
                .pvKans2030(getString(c, iPvKans))
                .windPotentieLandAantal(CsvUtils.asDouble(c, iWindLandN))
                .windPotentieLandTJ(CsvUtils.asDouble(c, iWindLandTJ))
                .windPotentieWaterAantal(CsvUtils.asDouble(c, iWindWaterN))
                .windPotentieWaterTJ(CsvUtils.asDouble(c, iWindWaterTJ))
                .windPotentieTotaalTJ(CsvUtils.asDouble(c, iWindTotTJ))
                .windPotentieTotaalGWh(CsvUtils.asDouble(c, iWindTotGWh))
                .windVermogenPerTurbineKW(CsvUtils.asDouble(c, iWindKW))
                .electricityDemandTotal_kWh(CsvUtils.asDouble(c, iElecTotaal))
                .gasDemandTotal_m3(CsvUtils.asDouble(c, iGasTotaal))
                .electricityDemandUnit(getString(c, iElecEenheid))
                .gasDemandUnit(getString(c, iGasEenheid))
                .bestelautosTotal(CsvUtils.asInt(c, iBestelTotaal))
                .vrachtautosTotal(CsvUtils.asInt(c, iVrachtTotaal));

        for (int i = 0; i < SECTOR_CODES.length; i++) {
            double elecVal = CsvUtils.asDouble(c, iElecSector[i]);
            double gasVal  = CsvUtils.asDouble(c, iGasSector[i]);
            String code = SECTOR_CODES[i].toUpperCase();
            switch (SECTOR_CODES[i]) {
                case "a":  builder.electricityDemandSectorA_kWh(elecVal).gasDemandSectorA_m3(gasVal);   break;
                case "bf": builder.electricityDemandSectorBF_kWh(elecVal).gasDemandSectorBF_m3(gasVal); break;
                case "gi": builder.electricityDemandSectorGI_kWh(elecVal).gasDemandSectorGI_m3(gasVal); break;
                case "hj": builder.electricityDemandSectorHJ_kWh(elecVal).gasDemandSectorHJ_m3(gasVal); break;
                case "kl": builder.electricityDemandSectorKL_kWh(elecVal).gasDemandSectorKL_m3(gasVal); break;
                case "mn": builder.electricityDemandSectorMN_kWh(elecVal).gasDemandSectorMN_m3(gasVal); break;
                case "oq": builder.electricityDemandSectorOQ_kWh(elecVal).gasDemandSectorOQ_m3(gasVal); break;
                case "ru": builder.electricityDemandSectorRU_kWh(elecVal).gasDemandSectorRU_m3(gasVal); break;
                default:   /* unreachable */ break;
            }
            if (CsvUtils.isMissing(c, iElecSector[i])) builder.markUnknown("electricityDemandSector" + code + "_kWh");
            if (CsvUtils.isMissing(c, iGasSector[i]))  builder.markUnknown("gasDemandSector" + code + "_m3");
        }

        markUnknownFields(c, builder);
        return builder.build();
    }

    /** bestelautos_totaal/vrachtautos_totaal deliberately not included: they were only added to kerncijfers_gemeenten_{jaar}.csv once the --bedrijfswagens/--gemeenten-potentie pipeline phase ran, but 0 there is also plausibly a real "no vans/trucks registered" for a tiny gemeente -- ambiguous either way, no better than the raw column already is. */
    private void markUnknownFields(String[] c, J_Municipality.Builder builder) {
        if (CsvUtils.isMissing(c, iPvDak))     builder.markUnknown("pvPotentieDakTJ");
        if (CsvUtils.isMissing(c, iPvLbg4))    builder.markUnknown("pvPotentieVeldLbg4TJ");
        if (CsvUtils.isMissing(c, iPvLbg10))   builder.markUnknown("pvPotentieVeldLbg10TJ");
        if (CsvUtils.isMissing(c, iPvLbg100))  builder.markUnknown("pvPotentieVeldLbg100TJ");
        if (CsvUtils.isMissing(c, iPvWater))   builder.markUnknown("pvPotentieWaterTJ");
        if (CsvUtils.isMissing(c, iPvTotTJ))   builder.markUnknown("pvPotentieTotaalTJ");
        if (CsvUtils.isMissing(c, iPvTotGWh))  builder.markUnknown("pvPotentieTotaalGWh");
        if (CsvUtils.isMissing(c, iPvKans))    builder.markUnknown("pvKans2030");
        if (CsvUtils.isMissing(c, iWindLandN)) builder.markUnknown("windPotentieLandAantal");
        if (CsvUtils.isMissing(c, iWindLandTJ)) builder.markUnknown("windPotentieLandTJ");
        if (CsvUtils.isMissing(c, iWindWaterN)) builder.markUnknown("windPotentieWaterAantal");
        if (CsvUtils.isMissing(c, iWindWaterTJ)) builder.markUnknown("windPotentieWaterTJ");
        if (CsvUtils.isMissing(c, iWindTotTJ))  builder.markUnknown("windPotentieTotaalTJ");
        if (CsvUtils.isMissing(c, iWindTotGWh)) builder.markUnknown("windPotentieTotaalGWh");
        if (CsvUtils.isMissing(c, iWindKW))     builder.markUnknown("windVermogenPerTurbineKW");
        if (CsvUtils.isMissing(c, iElecTotaal)) builder.markUnknown("electricityDemandTotal_kWh");
        if (CsvUtils.isMissing(c, iGasTotaal))  builder.markUnknown("gasDemandTotal_m3");
    }
}