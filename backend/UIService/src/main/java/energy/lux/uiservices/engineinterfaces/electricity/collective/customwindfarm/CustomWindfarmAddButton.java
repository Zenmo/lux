package energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.GISUtil;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

/**
 * The button that adds a wind park: makes one at the point the user clicked, on the transformer they picked.
 */
public class CustomWindfarmAddButton implements I_InputDefImplementation {
    private static final String OWNER = "Slider windfarm owner";

    private static final double DEFAULT_CAPACITY_KW = 1000;

    @Override
    public String getDutchDescription() {
        return "Met deze knop zet je een windpark op de kaart. "
                + "Kies een locatie en daarna het trafostation waar je het windpark op wilt aansluiten.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you place a wind park on the map. "
                + "Pick a location, then the substation you want to connect the wind park to.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(CustomGcButtonIds.ADD_WINDFARM, "Windpark", "Wind park", "el_collective", InputType.BUTTON);
    }

    /** What a press does. A project changes it by overriding this method in its own button. */
    public GridConnection press(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        return add(energyModel, lat, lon, gridNodeId);
    }

    public static GridConnection add(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = CustomGcUtil.requireGridNode(energyModel, gridNodeId);

        int windfarmNumber = CustomGcUtil.nextNumber(energyModel, CustomGcUtil.WINDFARM_ID_PREFIX);
        String id = CustomGcUtil.WINDFARM_ID_PREFIX + windfarmNumber;

        GridConnection windpark = energyModel.createGridConnectionDuringRuntime(
                GCEnergyProduction.class,
                id,
                OWNER,
                gn.p_gridNodeID,
                null
        );

        windpark.v_liveConnectionMetaData.setCapacities_kW(0.0, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        windpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAProduction(
                windpark,
                OL_EnergyAssetType.WINDMILL,
                "Custom Windpark",
                OL_EnergyCarriers.ELECTRICITY,
                DEFAULT_CAPACITY_KW,
                energyModel.p_timeParameters,
                energyModel.pp_windProduction_fr
        );

        GIS_Object area = CustomGcUtil.createAndLinkGisObject(
                energyModel,
                windpark,
                id,
                OL_GISObjectType.WINDFARM,
                GISUtil.calculateCircleCoordinates(lat, lon, GISUtil.WIND_TURBINE_AREA_M2),
                "Windpark " + windfarmNumber
        );

        CustomGcUtil.placeOnMap(windpark, area);
        return windpark;
    }
}
