package energy.lux.engine.gridconnections;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * The solar parks, wind parks and grid batteries a user adds while the model runs, by drawing them on the map.
 *
 * <p>The model holds them like any other connection. This class builds them, sizes them, changes their settings
 * and takes them out again. It keeps nothing of its own: a drawn connection is recognised by its id, and the
 * numbers in the names are counted on the model, so they are saved with it.
 */
public final class CustomGridConnections {

    /** The three things a user can draw. */
    public enum Kind {
        SOLARFARM(GCEnergyProduction.class, "Custom_Solarfarm_", "Slider solarfarm owner", "Zonnepark",
                OL_GISObjectType.SOLARFARM, true),
        WINDFARM(GCEnergyProduction.class, "Custom_Windfarm_", "Slider windfarm owner", "Windpark",
                OL_GISObjectType.WINDFARM, false),
        BATTERY(GCGridBattery.class, "Custom_Grid_Battery_", "Slider battery owner", "Buurtbatterij",
                OL_GISObjectType.BATTERY, false);

        private final Class<? extends GridConnection> gcClass;
        private final String idPrefix;
        private final String ownerId;
        private final String displayName;
        private final OL_GISObjectType shapeType;
        private final boolean drawnAsArea;

        Kind(Class<? extends GridConnection> gcClass, String idPrefix, String ownerId, String displayName,
             OL_GISObjectType shapeType, boolean drawnAsArea) {
            this.gcClass = gcClass;
            this.idPrefix = idPrefix;
            this.ownerId = ownerId;
            this.displayName = displayName;
            this.shapeType = shapeType;
            this.drawnAsArea = drawnAsArea;
        }

        /** A solar park is drawn corner by corner. A wind park and a battery are placed with one click. */
        public boolean isDrawnAsArea() {
            return drawnAsArea;
        }
    }

    /** Why a drawn area cannot become a solar park. */
    public enum AreaProblem {
        TOO_FEW_CORNERS,
        LINES_CROSS
    }

    /** The fewest corners a drawn area can have. */
    public static final int MIN_CORNERS = 3;

    private static final double M2_PER_HA = 10000.0;
    private static final double DEFAULT_POWER_KW = 1000;
    private static final double WINDFARM_FOOTPRINT_M2 = 1000;
    private static final double BATTERY_FOOTPRINT_M2 = 400;
    private static final double MIN_BATTERY_STORAGE_MWH = 0.2;
    private static final double MAX_BATTERY_STORAGE_MWH = 20;
    /** Room at the top of a range that ends at the current value, so rounding cannot push the value out of it. */
    private static final double RANGE_TOP_MARGIN = 1E-10;

    private CustomGridConnections() {
    }

    // ------------------------------------------------------------------ finding them

    /** Which kind of drawn connection this is, or null for a connection that came with the data. */
    public static Kind kindOf(GridConnection gc) {
        if (gc == null || gc.p_gridConnectionID == null) {
            return null;
        }
        for (Kind kind : Kind.values()) {
            if (kind.gcClass.isInstance(gc) && gc.p_gridConnectionID.startsWith(kind.idPrefix)) {
                return kind;
            }
        }
        return null;
    }

    /** Every drawn connection the model holds, switched on or not. */
    public static List<GridConnection> all(EnergyModel em) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            if (kindOf(gc) != null) {
                out.add(gc);
            }
        }
        return out;
    }

    /** The drawn connection with this id, or null when the model has none by that id. */
    public static GridConnection find(EnergyModel em, String id) {
        if (id == null) {
            return null;
        }
        for (GridConnection gc : all(em)) {
            if (id.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        return null;
    }

    /** The name the map and the settings show, like "Zonnepark 2". */
    public static String nameOf(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) {
            return gc.p_gridConnectionID;
        }
        String annotation = gc.c_connectedGISObjects.get(0).p_annotation;
        return annotation != null ? annotation : gc.p_gridConnectionID;
    }

    /** Whether the year has been run since this connection was drawn. */
    public static boolean hasResults(GridConnection gc) {
        return gc.getRapidRunData() != null;
    }

    // ------------------------------------------------------------------ adding and removing

    /**
     * What is wrong with an area the user drew, or null when it can become a solar park. The corners come as
     * latitude/longitude pairs.
     */
    public static AreaProblem checkArea(double[] ring) {
        if (ring == null || ring.length % 2 != 0 || ring.length < MIN_CORNERS * 2) {
            return AreaProblem.TOO_FEW_CORNERS;
        }
        List<GISUtil.GISPoint> corners = new ArrayList<>(ring.length / 2);
        for (int i = 0; i < ring.length; i += 2) {
            corners.add(new GISUtil.GISPoint(ring[i], ring[i + 1], 0));
        }
        return GISUtil.arePolygonEdgesSelfIntersecting(corners) ? AreaProblem.LINES_CROSS : null;
    }

    /**
     * Builds a solar park on the area the user drew, hung off the given transformer. It gets as many panels as
     * the project's average for that much land, and a contract just big enough for them.
     */
    public static GCEnergyProduction addSolarfarm(EnergyModel em, double[] ring, GridNode node) {
        AreaProblem problem = checkArea(ring);
        if (problem == AreaProblem.TOO_FEW_CORNERS) {
            throw new IllegalArgumentException("a solar park needs at least " + MIN_CORNERS + " corners");
        }
        if (problem == AreaProblem.LINES_CROSS) {
            throw new IllegalArgumentException("the drawn lines may not cross each other");
        }
        int number = nextNumber(em, Kind.SOLARFARM);
        GCEnergyProduction park = (GCEnergyProduction) em.createGridConnectionDuringRuntime(
                GCEnergyProduction.class, Kind.SOLARFARM.idPrefix + number, Kind.SOLARFARM.ownerId,
                node.p_gridNodeID, null);

        GIS_Object shape = addShape(em, park, Kind.SOLARFARM, number, ring);

        double installed_kW = GISUtil.polygonArea_m2(ring) / M2_PER_HA * em.avgc_data.avgSolarFieldPower_kWppha();
        double contract_kW = contractFor_kW(installed_kW);
        park.v_liveConnectionMetaData.setCapacities_kW(0.0, contract_kW, contract_kW);
        park.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
        park.v_liveAssetsMetaData.PVOrientation = OL_PVOrientation.SOUTH;

        new J_EAProduction(park, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installed_kW, em.p_timeParameters, em.pp_PVProduction35DegSouth_fr);

        placeOnShape(park, shape);
        return park;
    }

    /** Places a wind park of one 1 MW turbine where the user clicked, hung off the given transformer. */
    public static GCEnergyProduction addWindfarm(EnergyModel em, double lat, double lon, GridNode node) {
        int number = nextNumber(em, Kind.WINDFARM);
        GCEnergyProduction park = (GCEnergyProduction) em.createGridConnectionDuringRuntime(
                GCEnergyProduction.class, Kind.WINDFARM.idPrefix + number, Kind.WINDFARM.ownerId,
                node.p_gridNodeID, null);

        park.v_liveConnectionMetaData.setCapacities_kW(0.0, DEFAULT_POWER_KW, DEFAULT_POWER_KW);
        park.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAProduction(park, OL_EnergyAssetType.WINDMILL, "Custom Windpark", OL_EnergyCarriers.ELECTRICITY,
                DEFAULT_POWER_KW, em.p_timeParameters, em.pp_windProduction_fr);

        GIS_Object shape = addShape(em, park, Kind.WINDFARM, number,
                GISUtil.calculateCircleCoordinates(lat, lon, WINDFARM_FOOTPRINT_M2));
        placeOnShape(park, shape);
        return park;
    }

    /**
     * Places a 1 MW battery where the user clicked, hung off the given transformer. Its storage follows the
     * project's usual ratio between storage and power, and it starts out charging from local surpluses.
     */
    public static GCGridBattery addBattery(EnergyModel em, double lat, double lon, GridNode node) {
        int number = nextNumber(em, Kind.BATTERY);
        GCGridBattery battery = (GCGridBattery) em.createGridConnectionDuringRuntime(
                GCGridBattery.class, Kind.BATTERY.idPrefix + number, Kind.BATTERY.ownerId, node.p_gridNodeID, null);

        double storage_kWh = em.avgc_data.avgRatioBatteryCapacity_v_Power() * DEFAULT_POWER_KW;
        battery.v_liveConnectionMetaData.setCapacities_kW(DEFAULT_POWER_KW, DEFAULT_POWER_KW, DEFAULT_POWER_KW);
        battery.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAStorageElectric(battery, DEFAULT_POWER_KW, storage_kWh, 0.5, em.p_timeParameters);
        battery.f_setBatteryManagement(new J_BatteryManagementSelfConsumptionGridNode(battery, em.p_timeParameters));

        GIS_Object shape = addShape(em, battery, Kind.BATTERY, number,
                GISUtil.calculateSquareCoordinates(lat, lon, BATTERY_FOOTPRINT_M2));
        placeOnShape(battery, shape);
        return battery;
    }

    /**
     * Takes a drawn connection out of the model, with its assets and its shape. It also lets go of its transformer
     * and its owner, so nothing is left pointing at it.
     */
    public static void remove(EnergyModel em, GridConnection gc) {
        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);

        for (J_EA ea : new ArrayList<>(gc.c_energyAssets)) {
            ea.removeEnergyAsset();
        }

        for (GIS_Object shape : new ArrayList<>(gc.c_connectedGISObjects)) {
            shape.c_containedGridConnections.remove(gc);
            em.remove_pop_GIS_Objects(shape);
        }
        gc.c_connectedGISObjects.clear();

        if (gc.p_parentNodeElectric != null) {
            gc.p_parentNodeElectric.c_connectedGridConnections.remove(gc);
        }
        if (gc.p_owner != null) {
            gc.p_owner.c_ownedGridConnections.remove(gc);
        }

        em.c_pausedGridConnections.remove(gc);
        em.c_gridConnections.remove(gc);
        if (gc instanceof GCEnergyProduction production) {
            em.remove_EnergyProductionSites(production);
        } else if (gc instanceof GCGridBattery gridBattery) {
            em.remove_GridBatteries(gridBattery);
        }
    }

    // ------------------------------------------------------------------ solar park settings

    /** The size of a drawn solar park's own area, in hectares. */
    public static double area_ha(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) {
            return 0.0;
        }
        return GISUtil.polygonArea_m2(ringOf(gc.c_connectedGISObjects.get(0))) / M2_PER_HA;
    }

    /** The panel power of a drawn solar park. */
    public static double solarPower_kW(GridConnection gc) {
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        return pv != null ? pv.getCapacityElectric_kW() : 0.0;
    }

    /** The panel power of a drawn solar park, per hectare of its area. */
    public static double solarPower_kWpha(GridConnection gc) {
        double area_ha = area_ha(gc);
        return area_ha > 0 ? solarPower_kW(gc) / area_ha : 0.0;
    }

    /** Resizes the panels to this power per hectare. The contract follows, rounded up to the next 10 kW. */
    public static void setSolarPower_kWpha(GridConnection gc, double power_kWpha) {
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) {
            return;
        }
        double installed_kW = power_kWpha * area_ha(gc);
        double contract_kW = contractFor_kW(installed_kW);
        pv.setCapacityElectric_kW(installed_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, contract_kW, contract_kW);
    }

    /** The power per hectare a solar park can be given: 80% to 120% of the project's average. */
    public static double[] solarPowerRange_kWpha(EnergyModel em) {
        double average_kWpha = em.avgc_data.avgSolarFieldPower_kWppha();
        return new double[] {(int) (0.8 * average_kWpha), (int) (1.2 * average_kWpha)};
    }

    /** Which way the panels of a drawn solar park face. */
    public static OL_PVOrientation solarOrientation(EnergyModel em, GridConnection gc) {
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv != null && pv.getProfilePointer() == em.pp_PVProduction15DegEastWest_fr) {
            return OL_PVOrientation.EASTWEST;
        }
        return OL_PVOrientation.SOUTH;
    }

    /** Turns the panels of a drawn solar park south or east-west. Their power stays the same. */
    public static void setSolarOrientation(EnergyModel em, GridConnection gc, OL_PVOrientation orientation) {
        if (orientation != OL_PVOrientation.SOUTH && orientation != OL_PVOrientation.EASTWEST) {
            throw new IllegalArgumentException("a drawn solar park faces south or east-west, not " + orientation);
        }
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) {
            return;
        }
        boolean south = orientation == OL_PVOrientation.SOUTH;
        double installed_kW = pv.getCapacityElectric_kW();
        pv.removeEnergyAsset();
        new J_EAProduction(gc, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installed_kW, em.p_timeParameters,
                south ? em.pp_PVProduction35DegSouth_fr : em.pp_PVProduction15DegEastWest_fr);
        gc.v_liveAssetsMetaData.PVOrientation = orientation;
    }

    /** The contract a drawn solar park can have: up to its panel power, rounded up to the next 10 kW. */
    public static double[] solarContractRange_kW(GridConnection gc) {
        return new double[] {0, contractFor_kW(solarPower_kW(gc))};
    }

    // ------------------------------------------------------------------ wind park settings

    /** The turbine power of a drawn wind park. */
    public static double windPower_MW(GridConnection gc) {
        J_EAProduction turbine = productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        return (turbine != null ? turbine.getCapacityElectric_kW() : 0.0) / 1000.0;
    }

    /** Resizes the turbine. The contract and the connection follow. */
    public static void setWindPower_MW(GridConnection gc, double power_MW) {
        J_EAProduction turbine = productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        if (turbine == null) {
            return;
        }
        double power_kW = power_MW * 1000.0;
        turbine.setCapacityElectric_kW(power_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, power_kW, power_kW);
    }

    /** The turbine power a wind park can be given: up to the largest turbine that exists on land. */
    public static double[] windPowerRange_MW(EnergyModel em) {
        return new double[] {0.1, em.avgc_data.largestWindTurbine_land_MW()};
    }

    /** The contract a drawn wind park can have: up to its turbine power. */
    public static double[] windContractRange_MW(GridConnection gc) {
        return new double[] {0, windPower_MW(gc) + RANGE_TOP_MARGIN};
    }

    // ------------------------------------------------------------------ the contract of a park

    /** How much a drawn park may feed into the grid by contract. */
    public static double contractedFeedin_kW(GridConnection gc) {
        return gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
    }

    /** Changes the contract of a drawn park. The connection itself stays as big as it was. */
    public static void setContractedFeedin_kW(GridConnection gc, double contract_kW) {
        double physical_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        gc.v_liveConnectionMetaData.setCapacities_kW(0, contract_kW, physical_kW);
    }

    /** The contract of a drawn park, in MW. */
    public static double contractedFeedin_MW(GridConnection gc) {
        return contractedFeedin_kW(gc) / 1000.0;
    }

    /** Changes the contract of a drawn park, given in MW. */
    public static void setContractedFeedin_MW(GridConnection gc, double contract_MW) {
        setContractedFeedin_kW(gc, contract_MW * 1000.0);
    }

    // ------------------------------------------------------------------ battery settings

    /** How much a drawn battery can store. */
    public static double batteryStorage_MWh(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getStorageCapacity_kWh() / 1000.0 : 0.0;
    }

    /** Resizes the storage. The charge power follows at the project's usual ratio between the two. */
    public static void setBatteryStorage_MWh(EnergyModel em, GridConnection gc, double storage_MWh) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        double power_kW = storage_MWh / em.avgc_data.avgRatioBatteryCapacity_v_Power() * 1000.0;
        asset.setStorageCapacity_kWh(storage_MWh * 1000.0, gc);
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }

    /** The storage a drawn battery can be given. */
    public static double[] batteryStorageRange_MWh() {
        return new double[] {MIN_BATTERY_STORAGE_MWH, MAX_BATTERY_STORAGE_MWH};
    }

    /** How fast a drawn battery can charge and discharge. */
    public static double batteryPower_MW(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getCapacityElectric_kW() / 1000.0 : 0.0;
    }

    /** Changes the charge power. The storage stays where it is; the connection follows the power. */
    public static void setBatteryPower_MW(GridConnection gc, double power_MW) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        double power_kW = power_MW * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }

    /**
     * The charge power a drawn battery can be given: from half of what the smallest storage would get, up to what
     * its current storage gets at the project's usual ratio.
     */
    public static double[] batteryPowerRange_MW(EnergyModel em, GridConnection gc) {
        double ratio = em.avgc_data.avgRatioBatteryCapacity_v_Power();
        return new double[] {MIN_BATTERY_STORAGE_MWH / ratio / 2, batteryStorage_MWh(gc) / ratio + RANGE_TOP_MARGIN};
    }

    /** What a drawn battery is steered by: local surpluses, the peaks of its transformer, or the price. */
    public static OL_BatteryOperationMode batteryOperationMode(GridConnection gc) {
        I_BatteryManagement current = gc.f_getBatteryManagement();
        if (current instanceof J_BatteryManagementPeakShaving) {
            return OL_BatteryOperationMode.PEAK_SHAVING_PARENT_NODE;
        }
        if (current instanceof J_BatteryManagementPrice) {
            return OL_BatteryOperationMode.PRICE;
        }
        return OL_BatteryOperationMode.SELF_CONSUMPTION_PARENT_NODE;
    }

    /** Changes what a drawn battery is steered by. */
    public static void setBatteryOperationMode(EnergyModel em, GridConnection gc, OL_BatteryOperationMode mode) {
        I_BatteryManagement management = switch (mode) {
            case PEAK_SHAVING_PARENT_NODE -> {
                J_BatteryManagementPeakShaving peakShaving = new J_BatteryManagementPeakShaving(gc, em.p_timeParameters);
                peakShaving.setTarget(gc.p_parentNodeElectric);
                yield peakShaving;
            }
            case PRICE -> new J_BatteryManagementPrice(gc, em.p_timeParameters);
            case SELF_CONSUMPTION_PARENT_NODE -> new J_BatteryManagementSelfConsumptionGridNode(gc, em.p_timeParameters);
            default -> throw new IllegalArgumentException("a drawn battery cannot be steered by " + mode);
        };
        gc.f_setBatteryManagement(management);
    }

    // ------------------------------------------------------------------ helpers

    /**
     * The next number for a kind. It is one above the highest this model has ever handed out, so the name of a
     * removed connection is never given to a new one.
     */
    private static int nextNumber(EnergyModel em, Kind kind) {
        int highest = em.customGridConnectionNumbers.getOrDefault(kind.name(), 0);
        for (GridConnection gc : all(em)) {
            if (kindOf(gc) != kind) {
                continue;
            }
            try {
                highest = Math.max(highest, Integer.parseInt(gc.p_gridConnectionID.substring(kind.idPrefix.length())));
            } catch (NumberFormatException ignored) {
                // an id this class did not write carries no number
            }
        }
        em.customGridConnectionNumbers.put(kind.name(), highest + 1);
        return highest + 1;
    }

    private static GIS_Object addShape(EnergyModel em, GridConnection gc, Kind kind, int number, double[] ring) {
        GIS_Object shape = em.add_pop_GIS_Objects();
        shape.energyModel = em;
        shape.p_id = gc.p_gridConnectionID;
        shape.p_GISObjectType = kind.shapeType;
        shape.p_annotation = kind.displayName + " " + number;
        shape.p_latitude = ring[0];
        shape.p_longitude = ring[1];
        shape.setLatLon(shape.p_latitude, shape.p_longitude);
        shape.p_GISRegion_coords = toWkt(ring);

        shape.c_containedGridConnections.add(gc);
        gc.c_connectedGISObjects.add(shape);
        return shape;
    }

    private static void placeOnShape(GridConnection gc, GIS_Object shape) {
        gc.p_latitude = shape.p_latitude;
        gc.p_longitude = shape.p_longitude;
        gc.setLatLon(gc.p_latitude, gc.p_longitude);
    }

    /** Writes the corners as the shape text the map reads, longitude first. */
    private static String toWkt(double[] ring) {
        StringBuilder wkt = new StringBuilder("POLYGON ((");
        for (int i = 0; i < ring.length; i += 2) {
            if (i > 0) {
                wkt.append(',');
            }
            wkt.append(ring[i + 1]).append(',').append(ring[i]);
        }
        return wkt.append("))").toString();
    }

    /** Reads back the corners {@link #toWkt} wrote, as latitude/longitude pairs. */
    private static double[] ringOf(GIS_Object shape) {
        String wkt = shape.p_GISRegion_coords;
        if (wkt == null || !wkt.contains("((") || !wkt.contains("))")) {
            return new double[0];
        }
        String[] numbers = wkt.substring(wkt.indexOf("((") + 2, wkt.lastIndexOf("))")).split(",");
        double[] ring = new double[numbers.length - numbers.length % 2];
        for (int i = 0; i + 1 < numbers.length; i += 2) {
            ring[i] = Double.parseDouble(numbers[i + 1].trim());
            ring[i + 1] = Double.parseDouble(numbers[i].trim());
        }
        return ring;
    }

    /** A contract just big enough for this much power: rounded up to the next 10 kW. */
    private static double contractFor_kW(double power_kW) {
        return Math.ceil(power_kW / 10.0) * 10.0;
    }

    private static J_EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) {
                return ea;
            }
        }
        return null;
    }
}
