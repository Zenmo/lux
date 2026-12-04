package energy.lux.engine.gridconnections;

import energy.lux.engine.dataclasses.RegionScenarioData;
import energy.lux.engine.energyassets.J_EAConversionGasCHP;
import energy.lux.engine.energyassets.J_EAProduction;
import java.util.ArrayList;
import java.util.List;

public class GCNeighborhood extends GridConnection {

    //Additional Info
    public String p_municipalityCode;
    public double surfaceAreaLand_ha;

    public int p_nbHouseholds;
    public int p_nbCompaniesTotal;
    public int p_nbServices;
    public int p_nbIndustry;
    public int p_nbAgriculture;

    //Assets
    public J_EAConversionGasCHP p_chpAsset;

    //Slider starting points
    public List<J_EAProduction> existingSolarfarms = new ArrayList<>();
    public List<J_EAProduction> existingWindfarms = new ArrayList<>();
    public int v_nbCurrentHouseholdsWithBattery;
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
