package energy.lux.engine.gridconnections;

import energy.lux.engine.dataclasses.RegionScenarioData;
import energy.lux.engine.energyassets.EAConversionGasCHP;
import energy.lux.engine.energyassets.EAProduction;
import java.util.ArrayList;
import java.util.List;

public class GCNeighborhood extends GridConnection {

    //Additional Info
    public String municipalityCode;
    public double surfaceAreaLand_ha;

    public int numberOfHouseholds;
    public int numberOfCompaniesTotal;
    public int numberOfServices;
    public int numberOfIndustry;
    public int numberOfAgriculture;

    //Assets
    public EAConversionGasCHP chpAsset;

    //Slider starting points
    public List<EAProduction> existingSolarfarms = new ArrayList<>();
    public List<EAProduction> existingWindfarms = new ArrayList<>();
    public int numberOfCurrentHouseholdsWithBattery;
    public double householdsWithBattery_pct;
    //Size of one home battery (the neighbourhood battery holds all of them)
    public double batteryStoragePerHousehold_kWh;
    public double batteryPowerPerHousehold_kW;

    //Potentials
    public double rooftopPVPotentialHouseholds_kW;
    public double rooftopPVPotentialCompanies_kW;

    //Scenario information
    public RegionScenarioData regionScenarioData;
}
