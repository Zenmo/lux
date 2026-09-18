package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import java.util.ArrayList;
import java.util.List;

/**
 * The main dashboard's three tabs — ELECTRICITY, HEAT and MOBILITY — as one part of the {@link InputCatalog}.
 *
 * <p>This is {@code UI_Tabs}: the object the source hands a collection of grid connections and which then
 * builds {@code tabElectricity}, {@code tabHeating} and {@code tabMobility} over it. The energy hub embeds a
 * SECOND {@code UI_Tabs} in exactly the same way ({@code f_initializeEnergyHubTabs}), which is why this class
 * holds no scope of its own: every {@link InputDef} it owns takes the {@link SliderScope} it is asked about,
 * so one set of defs answers for the whole area and for a hub alike.
 *
 * <p><b>The order is load-bearing</b> wherever one input's reader counts over what another has just changed:
 * rooftop PV must land before the home batteries whose denominator is houses-with-PV. Both sit inside
 * {@link ElectricityInputs} in that order, and the domains do not interleave, so appending them is enough.
 * This is NOT display order — the tabs and groups of the {@code GET /catalog} document are laid out by
 * {@code energy.lux.mapper.CatalogMapper}.
 *
 * <p>The three domain instances are held rather than discarded. They own the seeded RNGs the cooking, airco
 * and private-EV effects draw from — session streams, not model state — and it keeps them reachable for tests
 * and gives the pending vehicles-per-charger handover somewhere to be passed in
 * ({@code new MobilityInputs(em, vehiclesPerCharger)}).
 */
public final class DashboardInputs {
    private final ElectricityInputs electricity;
    private final HeatInputs heat;
    private final MobilityInputs mobility;
    private final List<InputDef> inputObjects;

    DashboardInputs(EnergyModel em) {
        this.electricity = new ElectricityInputs(em);
        this.heat = new HeatInputs(em);
        this.mobility = new MobilityInputs(em);
        List<InputDef> all = new ArrayList<>();
        all.addAll(this.electricity.getInputObjects());
        all.addAll(this.heat.getInputObjects());
        all.addAll(this.mobility.getInputObjects());
        this.inputObjects = List.copyOf(all);
    }

    /**
     * Every input the dashboard serves, electricity first, then heat, then mobility.
     *
     * <p>Every one of them is listed here whatever the scope: whether an input is SERVED is
     * {@link InputDef#isPresent} 's answer, asked per request.
     */
    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public ElectricityInputs electricity() {
        return this.electricity;
    }

    public HeatInputs heat() {
        return this.heat;
    }

    public MobilityInputs mobility() {
        return this.mobility;
    }
}
