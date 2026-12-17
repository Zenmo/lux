package energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.GISUtil;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

/**
 * The button that adds a battery: makes one at the point the user clicked, on the transformer they picked.
 */
public class CustomBatteryAddButton implements I_InputDefImplementation {
    private static final String OWNER = "Slider battery owner";

    private static final double AREA_M2 = 400;
    private static final double DEFAULT_CAPACITY_KW = 1000;

    @Override
    public String getDutchDescription() {
        return "Met deze knop zet je een batterij op de kaart. "
                + "Kies een locatie en daarna het trafostation waar je de batterij op wilt aansluiten.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you place a battery on the map. "
                + "Pick a location, then the substation you want to connect the battery to.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(CustomGcButtonIds.ADD_BATTERY, "Batterij", "Battery", "el_collective", InputType.BUTTON);
    }

    /** What a press does. A project changes it by overriding this method in its own button. */
    public GridConnection press(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        return add(energyModel, lat, lon, gridNodeId);
    }

    public static GridConnection add(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = CustomGcUtil.requireGridNode(energyModel, gridNodeId);

        int batteryNumber = CustomGcUtil.nextNumber(energyModel, CustomGcUtil.BATTERY_ID_PREFIX);
        String id = CustomGcUtil.BATTERY_ID_PREFIX + batteryNumber;

        GridConnection battery = energyModel.createGridConnectionDuringRuntime(
                GCGridBattery.class,
                id,
                OWNER,
                gn.p_gridNodeID,
                null
        );

        double storageCapacity_kWh = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * DEFAULT_CAPACITY_KW;
        battery.v_liveConnectionMetaData.setCapacities_kW(DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        battery.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAStorageElectric(battery, DEFAULT_CAPACITY_KW, storageCapacity_kWh, 0.5, energyModel.p_timeParameters);
        battery.f_setBatteryManagement(
                new J_BatteryManagementSelfConsumptionGridNode(battery, energyModel.p_timeParameters)
        );

        GIS_Object area = CustomGcUtil.createAndLinkGisObject(
                energyModel,
                battery,
                id,
                OL_GISObjectType.BATTERY,
                GISUtil.calculateSquareCoordinates(lat, lon, AREA_M2),
                "Batterij " + batteryNumber
        );

        CustomGcUtil.placeOnMap(battery, area);
        return battery;
    }
}
