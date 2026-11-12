package energy.lux.LUX_Demo_Model.woonwijk.scenarios;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.electricity.households.HouseholdBatteriesSlider;
import energy.lux.uiservices.engineinterfaces.electricity.households.HouseholdCookingSlider;
import energy.lux.uiservices.engineinterfaces.electricity.households.HouseholdPVSlider;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.engineinterfaces.mobility.households.HouseholdPrivateEVSlider;
import energy.lux.uiservices.engineinterfaces.mobility.households.PublicChargerSlider;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioFuturePlansCompanies;
import java.util.UUID;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getPublicChargers;

public class Scenario2030Solution implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Household presets
    private static final double ROOFTOP_PV_PCT = 50.0;
    private static final double HOME_BATTERIES_PCT = 100.0;
    private static final double ELECTRIC_COOKING_PCT = 40.0;
    private static final double HEAT_PUMP_PCT = 60.0;
    private static final double PRIVATE_EV_PCT = 30.0;

    //Seeds of the slider streams these presets stand in for
    private static final long COOKING_RNG_SEED = 20240701L;
    private static final long PRIVATE_PARKING_RNG_SEED = 20240701L;

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "2030: Oplossing"; }
    public String getScenarioNameEnglish(){ return "2030: Solution"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Dezelfde wijk in 2030 als het scenario erboven, maar nu mét opslag: " +
                "elk huis met zonnepanelen krijgt er een thuisbatterij bij en de drie " +
                "buurtbatterijen staan aan. Zonnepanelen, warmtepompen, elektrisch " +
                "koken en elektrisch rijden staan precies gelijk, zodat het verschil " +
                "alleen de opslag is.";
    }
    public String getScenarioInfoEnglish(){
        return  "The same neighbourhood in 2030 as the scenario above, but now with " +
                "storage: every house with solar panels also gets a home battery, and " +
                "the three neighbourhood batteries are switched on. Solar panels, heat " +
                "pumps, electric cooking and electric driving are set exactly the same, " +
                "so the only difference is the storage.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //First set to future plans (default company scenario)
        ScenarioFuturePlansCompanies.applyFuturePlansCompanies(energyModel);

        //Then the household slider presets and the named-asset toggle
        f_projectSpecificScenarioSettings(energyModel);

        return energyModel;
    }

    /**
     * The household presets, applied through the same engine-interface setters the sliders are bound to, plus
     * the named-asset toggle.
     *
     * <p>Two things the slider catalogue does implicitly and this has to do explicitly. The ORDER is
     * load-bearing: rooftop PV lands before the home batteries, whose denominator is houses-with-PV. And
     * {@code f_updateActiveAssetsMetaData} runs between the steps, because that denominator is read off
     * {@code activeAssetFlows}, which the PV step has just changed.
     *
     * <p>The two setters that select houses at random draw from a dedicated seeded stream, freshly made here:
     * the same seed and the same first use as the slider's own, so the selection is the slider's selection.
     */
    private void f_projectSpecificScenarioSettings(EnergyModel energyModel) {
        HouseholdPVSlider.setPVSystemHouses(energyModel, ROOFTOP_PV_PCT, getActiveHouses(energyModel.f_getAllGridConnections()), energyModel.orderedCollections.orderedPVHouses);
        energyModel.f_updateActiveAssetsMetaData();

        HouseholdBatteriesSlider.setHouseholdBatteries(energyModel, HOME_BATTERIES_PCT, getActiveHouses(energyModel.f_getAllGridConnections()));
        energyModel.f_updateActiveAssetsMetaData();

        HouseholdCookingSlider.setElectricCooking(energyModel, ELECTRIC_COOKING_PCT, getActiveHouses(energyModel.f_getAllGridConnections()), new LoaderRandom.Seeded(COOKING_RNG_SEED));
        energyModel.f_updateActiveAssetsMetaData();

        HeatingSystemsUtil.setHeatingClamped(energyModel, getActiveHouses(energyModel.f_getAllGridConnections()), energyModel.orderedCollections.orderedHeatingHouses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, HEAT_PUMP_PCT);
        energyModel.f_updateActiveAssetsMetaData();

        HouseholdPrivateEVSlider.setVehiclesPrivateParking_pct(energyModel, PRIVATE_EV_PCT, getActiveHouses(energyModel.f_getAllGridConnections()), energyModel.orderedCollections.orderedVehiclesPrivateParking, new LoaderRandom.Seeded(PRIVATE_PARKING_RNG_SEED));
        energyModel.f_updateActiveAssetsMetaData();

        PublicChargerSlider.setNrOfPublicChargers(energyModel, PublicChargerSlider.nrOfPublicChargersRange(energyModel, getPublicChargers(energyModel.f_getAllGridConnections()))[1], getPublicChargers(energyModel.f_getAllGridConnections()), energyModel.orderedCollections.orderedPublicChargers);
        energyModel.f_updateActiveAssetsMetaData();

        //Unpause assets
        GridConnection BatteryB1 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B1"));
        GridConnection BatteryB2 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B2"));
        GridConnection BatteryB3 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B3"));
        BatteryB1.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
        BatteryB2.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
        BatteryB3.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
    }
}
