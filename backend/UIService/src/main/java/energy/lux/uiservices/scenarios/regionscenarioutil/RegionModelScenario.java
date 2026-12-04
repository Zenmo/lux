package energy.lux.uiservices.scenarios.regionscenarioutil;

import static com.anylogic.engine.Utilities.traceln;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.uiservices.scenarios.I_Scenario;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public abstract class RegionModelScenario implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();
    protected Map<String, GCNBHScenarioSettings> regionScenarioSettingsMap = new LinkedHashMap<>();

    public UUID getScenarioUUID() {
        return scenarioUUID;
    }

    public Map<String, GCNBHScenarioSettings> getRegionScenarioSettingsMap() {
        return regionScenarioSettingsMap;
    }

    public EnergyModel applyScenario(EnergyModel energyModel) {
        if (regionScenarioSettingsMap.isEmpty()) {
            throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " was not initialized");
        }
        for (GCNeighborhood nbh : energyModel.Neighborhoods) {
            GCNBHScenarioSettings settings = regionScenarioSettingsMap.get(nbh.p_gridConnectionID);
            if (settings == null) {
                traceln("Warning - scenario " + getScenarioNameEnglish() + " has no settings for neighborhood " + nbh.p_gridConnectionID);
                continue;
            }
            GCNBHScenarioSetter.setGCNBHScenario(nbh, settings, energyModel);
        }
        Integer scenarioYear = getScenarioYear();
        if (scenarioYear != null) {
            energyModel.f_setElectricityPriceScenarioYear(scenarioYear);
        }
        return energyModel;
    }

    /**
     * The year this scenario describes; the model takes the electricity price of that scenario year from the loaded
     * profiles, so the price follows both the weather year of the profiles and the energy system of this year.
     * Null (default): the year of the current situation, the price the model was loaded with.
     */
    public Integer getScenarioYear() {
        return null;
    }
}
