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
import energy.lux.uiservices.engineinterfaces.I_InputDefDrawOnMapImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDefDrawOnMap;

/**
 * The button that adds a battery: makes one at the point the user clicked, on the transformer they picked.
 */
public class CustomBatteryAddButton implements I_InputDefDrawOnMapImplementation {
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
    public InputDefDrawOnMap getInputDefDrawOnMap() {
        return new InputDefDrawOnMap(
                CustomGcButtonIds.ADD_BATTERY,
                "Batterij",
                "Battery",
                (em, place, gridNodeId) -> add(em, place[0], place[1], gridNodeId)
        );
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

        new J_EAStorageElectric(battery, DEFAULT_CAPACITY_KW, storageCapacity_kWh, energyModel.avgc_data.avgRoundTripEfficiencyBattery_fr(), 0.5, energyModel.p_timeParameters);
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
