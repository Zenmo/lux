package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import java.util.ArrayList;
import java.util.List;

/**
 * The main dashboard's three tabs — ELECTRICITY, HEAT and MOBILITY — as one category of the
 * {@link InputCatalog}.
 *
 * <p>This is {@code UI_Tabs}: the object the source hands a collection of grid connections and which then
 * builds {@code tabElectricity}, {@code tabHeating} and {@code tabMobility} over it. The energy hub embeds
 * a SECOND {@code UI_Tabs} in exactly the same way ({@code f_initializeEnergyHubTabs}), which is why this
 * class holds no connections of its own: they are handed in per request, so one set of {@link InputDef}s
 * answers for the whole area and for a hub alike.
 *
 * <p>What this category holds is the definitions and their order; reading and writing them is
 * {@link InputCatalog}'s, since that is the one door the server knocks on and the place a second category
 * with inputs of its own would join.
 *
 * <p><b>The order of {@link #getInputObjects()} is load-bearing</b> wherever one input's reader counts
 * over what another has just changed: rooftop PV must land before the home batteries whose denominator is
 * houses-with-PV. Both sit inside {@link ElectricityInputs} in that order, and the domains do not
 * interleave, so appending them is enough. This is NOT display order — the tabs and groups of the
 * {@code GET /catalog} document are laid out by {@code energy.lux.mapper.CatalogMapper}. A caller applying
 * a BATCH of values walks this list rather than its own request, or that ordering is lost.
 *
 * <p>The three domain instances are held rather than discarded. They own the seeded RNGs the cooking, airco
 * and private-EV effects draw from — session streams, not model state — and it keeps them reachable for
 * tests and gives the pending vehicles-per-charger handover somewhere to be passed in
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
     * Every input the dashboard defines, in APPLY order: electricity first, then heat, then mobility.
     *
     * <p>ALL of them, whichever connections are asked about. Which inputs exist is settled once, at
     * construction, from the project the model was loaded for; narrowing the connections — an energy hub
     * asking over its own members — narrows the VALUES and RANGES those inputs report and nothing else.
     * An energy hub is shown the same rail as the whole area, same rows in the same order.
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
