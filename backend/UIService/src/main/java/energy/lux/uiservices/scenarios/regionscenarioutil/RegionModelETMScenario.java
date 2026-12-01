package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class RegionModelETMScenario extends RegionModelScenario {

    private record FetchedScenario(ETMScenarioData etm, Map<String, GCNBHScenarioSettings> settings) {
    }

    private List<ETMScenarioData> etmScenarios = List.of();
    public abstract List<Integer> getETMKeys();

    /**
     * The Excel file with the override sheets, by convention RegionScenarios_{project}.xlsx in the project's data
     * folder. Needed only when getExcelOverrideSheetName is filled in.
     */
    public Path getExcelOverrideFile() {
        return null;
    }

    /**
     * The sheet of getExcelOverrideFile whose filled-in cells override what this scenario derives from ETM (see
     * ExcelRegionScenarioReader). Null or empty: the plain ETM scenario.
     */
    public String getExcelOverrideSheetName() {
        return null;
    }

    private boolean hasExcelOverrides() {
        String sheetName = getExcelOverrideSheetName();
        return sheetName != null && !sheetName.isBlank();
    }

    public String getScenarioInfoDutch() {
        StringBuilder info = new StringBuilder("Scenario uit het Energietransitiemodel.");
        for (ETMScenarioData etm : etmScenarios) {
            info.append(" ").append(etm.savedScenarioTitle()).append(" (opgeslagen op ").append(etm.savedScenarioDate()).append(", ETM-scenario bijgewerkt op ").append(etm.scenarioUpdatedDate()).append(").");
        }
        if (hasExcelOverrides()) {
            info.append(" Aangepast met Excel-blad ").append(getExcelOverrideSheetName()).append(".");
        }
        return info.toString();
    }

    public String getScenarioInfoEnglish() {
        StringBuilder info = new StringBuilder("Scenario from the Energy Transition Model.");
        for (ETMScenarioData etm : etmScenarios) {
            info.append(" ").append(etm.savedScenarioTitle()).append(" (saved on ").append(etm.savedScenarioDate()).append(", ETM scenario updated on ").append(etm.scenarioUpdatedDate()).append(").");
        }
        if (hasExcelOverrides()) {
            info.append(" Adjusted with Excel sheet ").append(getExcelOverrideSheetName()).append(".");
        }
        return info.toString();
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

    private ExcelScenarioOverrides readExcelOverrides(EnergyModel energyModel) {
        if (!hasExcelOverrides()) {
            return ExcelScenarioOverrides.NONE;
        }
        if (getExcelOverrideFile() == null) {
            throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " reads Excel sheet " + getExcelOverrideSheetName() + ", but getExcelOverrideFile gives no file");
        }
        try {
            return new ExcelRegionScenarioReader().read(getExcelOverrideFile(), getExcelOverrideSheetName(), energyModel.Neighborhoods);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private FetchedScenario fetchAndBuild(int etmKey, EnergyModel energyModel, ExcelScenarioOverrides overrides) {
        ETMScenarioData etm = fetch(etmKey);
        List<GCNeighborhood> scope = etm.areaCode().startsWith("GM") ? findAll(energyModel.Neighborhoods, nbh -> etm.municipalityCode().equals(nbh.p_municipalityCode)) : energyModel.Neighborhoods;
        Map<String, GCNBHScenarioSettings> settings = ETMScenarioSettingsBuilder.build(etm, scope, energyModel.avgc_data);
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
