package energy.lux.esdl;

import energy.lux.esdl.EsdlGrid.Connections;
import energy.lux.esdl.EsdlGrid.Node;
import esdl.Area;
import esdl.Asset;
import esdl.Battery;
import esdl.Bus;
import esdl.Carrier;
import esdl.Carriers;
import esdl.Consumer;
import esdl.ElectricityCommodity;
import esdl.ElectricityDemand;
import esdl.EnergySystem;
import esdl.EnergySystemInformation;
import esdl.EsdlFactory;
import esdl.HeatCommodity;
import esdl.HeatDemandTypeEnum;
import esdl.HeatingDemand;
import esdl.InPort;
import esdl.Instance;
import esdl.MultiplierEnum;
import esdl.OutPort;
import esdl.PVInstallation;
import esdl.PhysicalQuantityEnum;
import esdl.Point;
import esdl.QuantityAndUnitReference;
import esdl.QuantityAndUnitType;
import esdl.QuantityAndUnits;
import esdl.TimeSeriesProfile;
import esdl.Transformer;
import esdl.Transport;
import esdl.UnitEnum;
import esdl.WindTurbine;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Builds the ESDL energy system of a model. The grid nodes are transformers and buses with their capacity, linked from
 * the top down through their ports. The loads sit only on the demands, producers and batteries on the grid nodes, as
 * power in kW per time step, so the load of every grid node is what the assets on and below it take minus what they
 * produce. A heat demand has a heat port in and out, both left unconnected, so it can be linked to a heat network of
 * choice.
 */
final class EsdlBuilder {
    private static final EsdlFactory ESDL = EsdlFactory.eINSTANCE;
    //The model does not know the voltages of its grid nodes. These are the usual ones in the Netherlands.
    static final double HIGH_VOLTAGE_V = 110_000;
    static final double MEDIUM_VOLTAGE_V = 10_000;
    static final double LOW_VOLTAGE_V = 400;
    //The id endings of the assets on a grid node, by which the checks find them back
    static final String USE = "_use";
    static final String USE_FOR_HEATING = "_use_for_heating";
    static final String SOLAR = "_solar";
    static final String WIND = "_wind";
    static final String BATTERY = "_battery";
    static final String HEAT = "_heat";
    private final Date start;
    private final int timeStep_s;
    private final ElectricityCommodity electricity;
    private final HeatCommodity heat;
    private final QuantityAndUnitType kilowatt;

    private EsdlBuilder(OffsetDateTime start, double timeStep_h) {
        this.start = Date.from(start.toInstant());
        this.timeStep_s = (int) Math.round(timeStep_h * 3600);
        this.electricity = ESDL.createElectricityCommodity();
        this.electricity.setId("electricity");
        this.electricity.setName("Electricity");
        this.heat = ESDL.createHeatCommodity();
        this.heat.setId("heat");
        this.heat.setName("Heat");
        this.kilowatt = ESDL.createQuantityAndUnitType();
        this.kilowatt.setId("power_kW");
        this.kilowatt.setDescription("Power in kW");
        this.kilowatt.setPhysicalQuantity(PhysicalQuantityEnum.POWER);
        this.kilowatt.setMultiplier(MultiplierEnum.KILO);
        this.kilowatt.setUnit(UnitEnum.WATT);
    }

    /**
     * The energy system of a model: every electricity grid node from the top down, with what is on it.
     */
    static EnergySystem energySystem(
            String name,
            String description,
            String areaName,
            OffsetDateTime start,
            double timeStep_h,
            EsdlGrid grid
    ) {
        EsdlBuilder builder = new EsdlBuilder(start, timeStep_h);
        EnergySystem energySystem = ESDL.createEnergySystem();
        energySystem.setId(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString());
        energySystem.setName(name);
        energySystem.setDescription(description);
        energySystem.setEnergySystemInformation(builder.information());

        Area area = ESDL.createArea();
        area.setId(EsdlGrid.esdlId(areaName));
        area.setName(areaName);
        Instance instance = ESDL.createInstance();
        instance.setId(EsdlGrid.esdlId(areaName) + "_instance");
        instance.setName(name);
        instance.setArea(area);
        energySystem.getInstance().add(instance);

        for (Node root : grid.roots) {
            builder.node(root, null, area.getAsset());
        }
        return energySystem;
    }

    private EnergySystemInformation information() {
        Carriers carriers = ESDL.createCarriers();
        carriers.setId("carriers");
        carriers.getCarrier().addAll(List.<Carrier>of(electricity, heat));
        QuantityAndUnits units = ESDL.createQuantityAndUnits();
        units.setId("units");
        units.getQuantityAndUnit().add(kilowatt);
        EnergySystemInformation information = ESDL.createEnergySystemInformation();
        information.setId("information");
        information.setCarriers(carriers);
        information.setQuantityAndUnits(units);
        return information;
    }

    /**
     * A grid node, what is on it and everything below it. Its in port takes power from the out port of the node above.
     */
    private void node(Node node, OutPort above, List<Asset> assets) {
        String id = node.esdlId();
        Transport asset = switch (node.type == null ? OL_GridNodeType.LVLV : node.type) {
            //The voltages of a station between two high voltage grids are not known
            case HVHV -> transformer(0, 0);
            case HVMV -> transformer(HIGH_VOLTAGE_V, MEDIUM_VOLTAGE_V);
            case MVMV, SUBMV -> bus(MEDIUM_VOLTAGE_V);
            case MVLV -> transformer(MEDIUM_VOLTAGE_V, LOW_VOLTAGE_V);
            case LVLV -> bus(LOW_VOLTAGE_V);
        };
        asset.setId(id);
        asset.setName(node.id + ": " + kindName(node.type));
        asset.setCapacity(node.capacity_kW * 1000);
        asset.setGeometry(point(node.latitude, node.longitude));
        InPort in = inPort(id + "_in", electricity);
        OutPort out = outPort(id + "_out", electricity);
        if (above != null) {
            in.getConnectedTo().add(above);
        }
        asset.getPort().addAll(List.of(in, out));
        assets.add(asset);

        if (node.connections != null) {
            if (node.type == OL_GridNodeType.MVLV) {
                //The connections below a transformer hang on its low voltage grid
                Bus grid = bus(LOW_VOLTAGE_V);
                grid.setId(id + "_lv");
                grid.setName("Low voltage grid below " + node.id);
                grid.setGeometry(point(node.latitude, node.longitude));
                InPort gridIn = inPort(id + "_lv_in", electricity);
                OutPort gridOut = outPort(id + "_lv_out", electricity);
                gridIn.getConnectedTo().add(out);
                grid.getPort().addAll(List.of(gridIn, gridOut));
                assets.add(grid);
                connections(node, gridIn, gridOut, assets);
            } else {
                connections(node, in, out, assets);
            }
        }
        for (Node child : node.children) {
            node(child, out, assets);
        }
    }

    private static String kindName(OL_GridNodeType type) {
        if (type == null) {
            return "grid node";
        }
        return switch (type) {
            case HVHV -> "HV/HV station";
            case HVMV -> "HV/MV station";
            case MVMV -> "MV/MV station";
            case SUBMV -> "MV ring";
            case MVLV -> "MV/LV transformer";
            case LVLV -> "LV node";
        };
    }

    /**
     * What the use without heating on a node holds. A measured load is in it as the model loads it: cleaned of the
     * estimated production of the solar panels, or, for a measured net load, what the node took from the grid.
     */
    private static String useDescription(OL_GridNodeProfileLoaderType measuredLoad) {
        if (measuredLoad == null) {
            return "Everything on the grid connections that uses electricity, except heating: homes, companies, chargers"
                    + " and the rest, as the model calculates them. Negative where they feed back more than they take.";
        }
        if (measuredLoad == OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC) {
            return "Everything on the grid connections that uses electricity, except heating. The load of this grid node"
                    + " was measured: this holds what it took from the grid, plus what the model adds on top of it. What"
                    + " it fed back is in the solar production. Negative where they feed back more than they take.";
        }
        return "Everything on the grid connections that uses electricity, except heating. The load of this grid node was"
                + " measured: this is that load cleaned of the estimated production of the solar panels, plus what the"
                + " model adds on top of it. Negative where they feed back more than they take.";
    }

    /**
     * What the power and the production of the solar panels on a node hold. Where the load was measured with the
     * production of the panels below the node cleaned out, the model holds those panels as one installation on the
     * node. A measured net load keeps their feed-in, which has no power of its own.
     */
    private static String solarDescription(OL_GridNodeProfileLoaderType measuredLoad) {
        if (measuredLoad == OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC) {
            return "The power is that of the panels on the grid connections. The production also holds what this grid"
                    + " node fed back in its measured load; the panels behind that are not in the power.";
        }
        if (measuredLoad == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC) {
            return "The power and production of the panels on the grid connections. The panels below this measured grid"
                    + " node count as one installation facing south.";
        }
        return "The power and production of the panels on the grid connections.";
    }

    /**
     * The totals of the grid connections on a node. Demands and batteries take power from the out port of the grid,
     * producers feed it into its in port.
     */
    private void connections(Node node, InPort gridIn, OutPort gridOut, List<Asset> assets) {
        String id = node.esdlId();
        Connections connections = node.connections;
        if (connections.hasUse()) {
            assets.add(
                    electricityDemand(
                            id + USE,
                            "Electricity use without heating on " + node.id,
                            useDescription(connections.measuredLoad()),
                            node,
                            connections.use_kW(),
                            gridOut
                    )
            );
        }
        if (connections.hasUseForHeating()) {
            assets.add(
                    electricityDemand(
                            id + USE_FOR_HEATING,
                            "Electricity for heating on " + node.id,
                            "Heat pumps and electric heaters on the grid connections.",
                            node,
                            connections.heating_kW(),
                            gridOut
                    )
            );
        }
        if (connections.hasSolar()) {
            PVInstallation solar = ESDL.createPVInstallation();
            solar.setId(id + SOLAR);
            solar.setName("Solar panels on " + node.id);
            solar.setDescription(solarDescription(connections.measuredLoad()));
            solar.setPower(connections.solarPower_kWp() * 1000);
            solar.setGeometry(point(node.latitude, node.longitude));
            OutPort solarOut = outPort(id + SOLAR + "_out", electricity);
            solarOut.getProfile().add(profile(id + SOLAR + "_profile", solar.getName(), connections.solar_kW()));
            gridIn.getConnectedTo().add(solarOut);
            solar.getPort().add(solarOut);
            assets.add(solar);
        }

        if (connections.hasWind()) {
            WindTurbine wind = ESDL.createWindTurbine();
            wind.setId(id + WIND);
            wind.setName("Wind turbines on " + node.id);
            wind.setDescription("The power and production of the wind turbines on the grid connections.");
            wind.setPower(connections.windPower_kW() * 1000);
            wind.setGeometry(point(node.latitude, node.longitude));
            OutPort windOut = outPort(id + WIND + "_out", electricity);
            windOut.getProfile().add(profile(id + WIND + "_profile", wind.getName(), connections.wind_kW()));
            gridIn.getConnectedTo().add(windOut);
            wind.getPort().add(windOut);
            assets.add(wind);
        }

        if (connections.hasGridBatteries()) {
            Battery battery = ESDL.createBattery();
            battery.setId(id + BATTERY);
            battery.setName("Grid batteries on " + node.id);
            battery.setDescription("What the grid batteries take from the grid; negative where they feed back.");
            battery.setCapacity(connections.batteryCapacity_kWh() * 3.6e6);
            battery.setMaxChargeRate(connections.batteryPower_kW() * 1000);
            battery.setMaxDischargeRate(connections.batteryPower_kW() * 1000);
            battery.setGeometry(point(node.latitude, node.longitude));
            InPort batteryIn = inPort(id + BATTERY + "_in", electricity);
            batteryIn.getConnectedTo().add(gridOut);
            batteryIn.getProfile().add(profile(id + BATTERY + "_profile", battery.getName(), connections.battery_kW()));
            battery.getPort().add(batteryIn);
            assets.add(battery);
        }

        if (connections.hasHeat()) {
            HeatingDemand heatDemand = ESDL.createHeatingDemand();
            heatDemand.setId(id + HEAT);
            heatDemand.setName("Heat demand of the buildings on " + node.id);
            heatDemand.setDescription(
                    "Space heating and hot water of all buildings on the grid connections, whatever heats"
                    + " them. Without the losses of heat networks. The ports are left unconnected."
            );
            heatDemand.setType(HeatDemandTypeEnum.SH_AND_HTW);
            setPower(heatDemand, connections.heat_kW());
            heatDemand.setGeometry(point(node.latitude, node.longitude));
            InPort heatIn = inPort(id + HEAT + "_in", heat);
            heatIn.getProfile().add(profile(id + HEAT + "_profile", heatDemand.getName(), connections.heat_kW()));
            heatDemand.getPort().addAll(List.of(heatIn, outPort(id + HEAT + "_out", heat)));
            assets.add(heatDemand);
        }
    }

    private static Transformer transformer(double primary_V, double secondary_V) {
        Transformer transformer = ESDL.createTransformer();
        if (primary_V > 0) {
            transformer.setVoltagePrimary(primary_V);
        }
        if (secondary_V > 0) {
            transformer.setVoltageSecundary(secondary_V);
        }
        return transformer;
    }

    private static Bus bus(double voltage_V) {
        Bus bus = ESDL.createBus();
        bus.setVoltage(voltage_V);
        return bus;
    }

    private ElectricityDemand electricityDemand(
            String id,
            String name,
            String description,
            Node node,
            double[] power_kW,
            OutPort grid
    ) {
        ElectricityDemand demand = ESDL.createElectricityDemand();
        demand.setId(id);
        demand.setName(name);
        demand.setDescription(description);
        setPower(demand, power_kW);
        demand.setGeometry(point(node.latitude, node.longitude));
        InPort in = inPort(id + "_in", electricity);
        in.getConnectedTo().add(grid);
        in.getProfile().add(profile(id + "_profile", name, power_kW));
        demand.getPort().add(in);
        return demand;
    }

    /**
     * The power of a demand is the peak of its profile, as written. A demand that never takes power gets none.
     */
    private static void setPower(Consumer demand, double[] power_kW) {
        double peak_kW = toTheWatt(EsdlGrid.max(power_kW));
        if (peak_kW > 0) {
            demand.setPower(peak_kW * 1000);
        }
    }

    private InPort inPort(String id, Carrier carrier) {
        InPort port = ESDL.createInPort();
        port.setId(id);
        port.setName("In");
        port.setCarrier(carrier);
        return port;
    }

    private OutPort outPort(String id, Carrier carrier) {
        OutPort port = ESDL.createOutPort();
        port.setId(id);
        port.setName("Out");
        port.setCarrier(carrier);
        return port;
    }

    /**
     * A time series in kW, rounded to the watt, that starts at the start of the simulated year.
     */
    private TimeSeriesProfile profile(String id, String name, double[] power_kW) {
        TimeSeriesProfile profile = ESDL.createTimeSeriesProfile();
        profile.setId(id);
        profile.setName(name);
        profile.setStartDateTime(start);
        profile.setTimestep(timeStep_s);
        QuantityAndUnitReference unit = ESDL.createQuantityAndUnitReference();
        unit.setReference(kilowatt);
        profile.setProfileQuantityAndUnit(unit);
        List<Double> values = new ArrayList<>(power_kW.length);
        for (double value_kW : power_kW) {
            values.add(toTheWatt(value_kW));
        }
        profile.getValues().addAll(values);
        return profile;
    }

    private static double toTheWatt(double power_kW) {
        double rounded_kW = Math.round(power_kW * 1000) / 1000.0;
        return rounded_kW == 0 ? 0 : rounded_kW;
    }

    private static Point point(double latitude, double longitude) {
        Point point = ESDL.createPoint();
        point.setLat(latitude);
        point.setLon(longitude);
        return point;
    }
}
