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
        String priceProfile = getElectricityPriceProfile();
        if (priceProfile != null) {
            energyModel.f_setElectricityPriceProfile(priceProfile);
        }
        return energyModel;
    }

    /**
     * The price column of db_profiles this scenario runs with, e.g. day_ahead_price_nbnl_km_2050_eur_p_mwh for a 2050
     * scenario. Null (default): the price the model was loaded with.
     */
    public String getElectricityPriceProfile() {
        return null;
    }
}
