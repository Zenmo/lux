package energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import energy.lux.inputs.CustomGcButtonIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;

/**
 * The button that adds a solar park: makes one from the shape the user drew, on the transformer they picked.
 * It also checks such a shape, because a solar park is the only kind that is drawn as one.
 */
public class CustomSolarfarmAddButton implements I_InputDefImplementation {
    public static final int MIN_POLYGON_VERTICES = 3;
    public static final String TOO_FEW_CORNERS = "TOO_FEW_CORNERS";
    public static final String LINES_CROSS = "LINES_CROSS";

    private static final String OWNER = "Slider solarfarm owner";

    @Override
    public String getDutchDescription() {
        return "Met deze knop teken je een zonnepark op de kaart. "
                + "Klik de hoekpunten van het terrein aan en kies daarna het trafostation waar je het zonnepark op wilt aansluiten.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you draw a solar park on the map. "
                + "Click the corners of the site, then pick the substation you want to connect the solar park to.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(CustomGcButtonIds.ADD_SOLARFARM, "Zonnepark", "Solar park", "el_collective", InputType.BUTTON);
    }

    /** What a press does. A project changes it by overriding this method in its own button, as it can the two below. */
    public GridConnection press(EnergyModel energyModel, double[] ring, String gridNodeId) {
        return add(energyModel, ring, gridNodeId);
    }

    /** The problem with a drawn shape, or null when there is none. */
    public String checkShape(double[] ring) {
        return shapeProblem(ring);
    }

    /** The fewest corners a drawn shape may have. */
    public int minCorners() {
        return MIN_POLYGON_VERTICES;
    }

    public static GridConnection add(EnergyModel energyModel, double[] ring, String gridNodeId) {
        GridNode gn = CustomGcUtil.requireGridNode(energyModel, gridNodeId);
        requireRing(ring);

        int solarfarmNumber = CustomGcUtil.nextNumber(energyModel, CustomGcUtil.SOLARFARM_ID_PREFIX);
        String id = CustomGcUtil.SOLARFARM_ID_PREFIX + solarfarmNumber;

        GridConnection solarpark = energyModel.createGridConnectionDuringRuntime(
                GCEnergyProduction.class,
                id,
                OWNER,
                gn.p_gridNodeID,
                null
        );

        GIS_Object area = CustomGcUtil.createAndLinkGisObject(
                energyModel,
                solarpark,
                id,
                OL_GISObjectType.SOLARFARM,
                ring,
                "Zonnepark " + solarfarmNumber
        );

        double area_ha = GISUtil.polygonArea_m2(ring) / 10000.0;
        double installedCapacity_kW = area_ha * energyModel.avgc_data.avgSolarFieldPower_kWppha();
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;

        solarpark.v_liveConnectionMetaData.setCapacities_kW(0.0, maxContractedCapacity_kW, maxContractedCapacity_kW);
        solarpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
        solarpark.v_scenarioMetaData.PVOrientation = OL_PVOrientation.SOUTH;

        new J_EAProduction(
                solarpark,
                OL_EnergyAssetType.PHOTOVOLTAIC,
                "Custom PV",
                OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW,
                energyModel.p_timeParameters,
                energyModel.pp_PVProduction35DegSouth_fr
        );

        CustomGcUtil.placeOnMap(solarpark, area);
        return solarpark;
    }

    /** What is wrong with a drawn shape, or null when a solar park can be made from it. */
    public static String shapeProblem(double[] ring) {
        if (ring == null || ring.length < MIN_POLYGON_VERTICES * 2 || ring.length % 2 != 0) {
            return TOO_FEW_CORNERS;
        }
        List<GISUtil.GISPoint> vertices = new ArrayList<>(ring.length / 2);
        for (int i = 0; i < ring.length; i += 2) {
            vertices.add(new GISUtil.GISPoint(ring[i], ring[i + 1], 0));
        }
        return GISUtil.arePolygonEdgesSelfIntersecting(vertices) ? LINES_CROSS : null;
    }

    private static void requireRing(double[] ring) {
        String problem = shapeProblem(ring);
        if (TOO_FEW_CORNERS.equals(problem)) {
            throw new IllegalArgumentException(
                    "a custom solar park needs at least " + MIN_POLYGON_VERTICES + " corners"
            );
        }
        if (LINES_CROSS.equals(problem)) {
            throw new IllegalArgumentException("the drawn lines may not cross each other");
        }
    }
}
