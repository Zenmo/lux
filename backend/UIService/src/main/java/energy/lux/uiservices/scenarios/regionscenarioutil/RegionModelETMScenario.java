package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.uiservices.ProjectSettings;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public abstract class RegionModelETMScenario extends RegionModelScenario {

    private record FetchedScenario(ETMScenarioData etm, Map<String, GCNBHScenarioSettings> settings) {
    }

    private List<ETMScenarioData> etmScenarios = List.of();
    private boolean householdBatterySizeFromETM;

    public abstract List<Integer> getETMKeys();

    /** The end year of its ETM scenarios, which must all be the same. */
    @Override
    public Integer getScenarioYear() {
        Set<Integer> endYears = new TreeSet<>();
        etmScenarios.forEach(etm -> endYears.add(etm.endYear()));
        if (endYears.size() > 1) {
            throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " combines ETM scenarios with different end years " + endYears);
        }
        return endYears.isEmpty() ? null : endYears.iterator().next();
    }

    public String getScenarioInfoDutch() {
        StringBuilder info = new StringBuilder("Scenario uit het Energietransitiemodel.");
        for (ETMScenarioData etm : etmScenarios) {
            info.append(" ").append(etm.savedScenarioTitle()).append(" (opgeslagen op ").append(etm.savedScenarioDate()).append(", ETM-scenario bijgewerkt op ").append(etm.scenarioUpdatedDate()).append(").");
        }
        return info.toString();
    }

    public String getScenarioInfoEnglish() {
        StringBuilder info = new StringBuilder("Scenario from the Energy Transition Model.");
        for (ETMScenarioData etm : etmScenarios) {
            info.append(" ").append(etm.savedScenarioTitle()).append(" (saved on ").append(etm.savedScenarioDate()).append(", ETM scenario updated on ").append(etm.scenarioUpdatedDate()).append(").");
        }
        return info.toString();
    }

    @Override
    public void configure(ProjectSettings project) {
        householdBatterySizeFromETM = project.household_battery_size_from_etm();
    }

    @Override
    public void initialize(EnergyModel energyModel) {
        try {
            ExcelScenarioOverrides overrides = readExcelOverrides(energyModel);
            List<FetchedScenario> fetchedScenarios = getETMKeys().parallelStream().map(etmKey -> fetchAndBuild(etmKey, energyModel, overrides)).toList();
            Map<String, GCNBHScenarioSettings> regionSettings = new LinkedHashMap<>();
            Map<String, GCNBHScenarioSettings> municipalitySettings = new LinkedHashMap<>();
            List<ETMScenarioData> fetchedInputs = new ArrayList<>();
            Set<String> municipalityCodes = new HashSet<>();
            int nbRegionScenarios = 0;
            for (FetchedScenario fetched : fetchedScenarios) {
                ETMScenarioData etm = fetched.etm();
                fetchedInputs.add(etm);
                if (etm.areaCode().startsWith("GM")) {
                    if (!municipalityCodes.add(etm.municipalityCode())) {
                        throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " has more than one ETM scenario for municipality " + etm.municipalityCode());
                    }
                    if (fetched.settings().isEmpty()) {
                        traceln("Warning - ETM scenario " + etm.scenarioId() + " covers municipality " + etm.municipalityCode() + ", which has no neighborhoods in this model");
                    }
                    municipalitySettings.putAll(fetched.settings());
                } else {
                    nbRegionScenarios++;
                    if (nbRegionScenarios > 1) {
                        throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " has more than one ETM scenario above municipality level");
                    }
                    regionSettings.putAll(fetched.settings());
                }
            }
            regionSettings.putAll(municipalitySettings);
            etmScenarios = fetchedInputs;
            regionScenarioSettingsMap = regionSettings;
        } catch (RuntimeException e) {
            traceln("Warning - scenario " + getScenarioNameEnglish() + " could not be initialized: " + e.getMessage());
        }
    }

    /**
     * The overrides put on top of what this scenario takes from ETM. None for a plain ETM scenario;
     * RegionModelETMScenarioExcelOverride reads them from its Excel sheet.
     */
    protected ExcelScenarioOverrides readExcelOverrides(EnergyModel energyModel) {
        return ExcelScenarioOverrides.NONE;
    }

    private FetchedScenario fetchAndBuild(int etmKey, EnergyModel energyModel, ExcelScenarioOverrides overrides) {
        ETMScenarioData etm = fetch(etmKey);
        List<GCNeighborhood> scope = etm.areaCode().startsWith("GM") ? findAll(energyModel.Neighborhoods, nbh -> etm.municipalityCode().equals(nbh.p_municipalityCode)) : energyModel.Neighborhoods;
        HouseholdBatterySize householdBattery = householdBatterySizeFromETM ? HouseholdBatterySize.fromETM(etm) : HouseholdBatterySize.fromAVGC(energyModel.avgc_data);
        Map<String, GCNBHScenarioSettings> settings = ETMScenarioSettingsBuilder.build(etm, scope, householdBattery);
        for (GCNeighborhood nbh : scope) {
            settings.put(nbh.p_gridConnectionID, overrides.apply(nbh, settings.get(nbh.p_gridConnectionID), etm));
        }
        return new FetchedScenario(etm, settings);
    }

    private ETMScenarioData fetch(int etmKey) {
        ETMScenarioData etm = ETMScenarioData.fromSavedScenarioId(etmKey, getScenarioNameEnglish());
        if (etm.areaCode() == null) {
            throw new IllegalStateException("ETM scenario " + etmKey + " could not be fetched for scenario " + getScenarioNameEnglish());
        }
        return etm;
    }
}
