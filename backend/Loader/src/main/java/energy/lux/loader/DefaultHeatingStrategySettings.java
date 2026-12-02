package energy.lux.loader;

import org.apache.commons.lang3.tuple.Triple;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementPIcontrol;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementPIcontrolHybridHeatpump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementProfileHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementSimple;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;

public class DefaultHeatingStrategySettings {

    public DefaultHeatingStrategySettings() {}

        public void setDefaultHeatingStrategies(EnergyModel energyModel) {
        // Triples ( heatingType, hasThermalBuilding, hasHeatBuffer )
        Triple<OL_GridConnectionHeatingType, Boolean, Boolean> triple;

        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrol.class );
        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrol.class );

        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementProfileHybridHeatPump.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrolHybridHeatpump.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrolHybridHeatpump.class );

        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.IRON_POWDER_BURNER, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.IRON_POWDER_BURNER, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.IRON_POWDER_BURNER, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
    }
}