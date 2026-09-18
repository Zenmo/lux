package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static energy.lux.uiservices.inputs.GridConnectionGetters.*;

/**
 * WHICH grid connections a set of sliders addresses: every one in the model, or the members of one energy hub.
 *
 * <p>The main screen's sliders address the whole model; the energy-hub dashboard's address only the hub's
 * members. In the source that is the only difference between the two screens: {@code UI_EnergyHub} embeds its
 * own {@code UI_Tabs} and initialises it with the hub's coop instead of the model
 * ({@code f_initializeEnergyHubTabs}), and every tab then reads its connections back through
 * {@code uI_Tabs.f_getActiveSliderGridConnections_houses()} and friends.
 *
 * <p><b>A scope holds IDS and resolves them against the model it is handed</b> — the same rule
 * {@link InputCatalog} states for itself, and for the same reason. A dataset produces many
 * {@link EnergyModel} instances over a session (the loaded one, then a fresh deserialized one after every
 * scenario press); connection OBJECTS do not survive that, connection ids do. So a hub configured before a
 * scenario press still addresses the same connections after it, and nothing has to be rebuilt or dropped.
 * Every accessor here therefore takes the model, exactly as {@link GridConnectionGetters} does — this class is
 * those getters with a membership test in front of them.
 *
 * <p><b>The collective sliders are the exception that needs naming.</b> "Zon op land", "Wind op land" and
 * "Buurtbatterij capaciteit" do not spread over a collection — they set the capacity of ONE synthetic
 * 0-capacity connection the loader prepends ({@code energy.lux.loader.SliderGCBuilder}). There is a set for the
 * main screen and a separate set for the hub, so that moving the hub's solar slider builds a solar farm inside
 * the hub rather than in the area at large. Which set a scope names is the only branch in here.
 */
public final class SliderScope {
    /**
     * The three named 0-capacity connections the loader prepends for the energy hub. Their main-screen
     * counterparts are {@code GridConnectionGetters.MAIN_*_SLIDER_GC_ID}. The loader only creates these for a
     * dataset with more than one company building, so a project without them simply serves the hub no
     * collective sliders — the null gates in {@link ElectricityInputs} already cover that.
     */
    public static final String EHUB_SOLAR_SLIDER_GC_ID = "EnergyHub solarfarm slider";
    public static final String EHUB_WIND_SLIDER_GC_ID = "EnergyHub windfarm slider";
    public static final String EHUB_BATTERY_SLIDER_GC_ID = "EnergyHub battery slider";
    /**
     * {@code null} means "no membership test at all" — the whole model, whatever it currently holds.
     */
    private final Set<String> memberIds;
    private final String solarSliderGcId;
    private final String windSliderGcId;
    private final String batterySliderGcId;

    private SliderScope(Set<String> memberIds, String solarSliderGcId, String windSliderGcId, String batterySliderGcId) {
        this.memberIds = memberIds;
        this.solarSliderGcId = solarSliderGcId;
        this.windSliderGcId = windSliderGcId;
        this.batterySliderGcId = batterySliderGcId;
    }

    /**
     * Every connection the model holds — what the main screen's sliders address.
     *
     * <p>Takes no model on purpose: "all of them" is not a list to capture, it is the absence of a test. A
     * connection a user draws on the map after this was built is inside it, which is what keeps the collective
     * sliders' floor honest.
     */
    public static SliderScope wholeModel() {
        return new SliderScope(null, MAIN_SOLAR_SLIDER_GC_ID, MAIN_WIND_SLIDER_GC_ID, MAIN_BATTERY_SLIDER_GC_ID);
    }

    /**
     * Only the named connections, with the loader's {@code EnergyHub *} assets as the collective ones — what
     * an energy hub's sliders address when no member brings a slider connection of its own.
     */
    public static SliderScope ofConnections(Collection<String> gridConnectionIds) {
        return ofConnections(
                gridConnectionIds,
                EHUB_SOLAR_SLIDER_GC_ID,
                EHUB_WIND_SLIDER_GC_ID,
                EHUB_BATTERY_SLIDER_GC_ID
        );
    }

    /**
     * As above, with the collective connections named explicitly — {@code f_addSliderEAGridConnections} lets a
     * MEMBER that is itself a slider connection take that role, and only falls back to the loader's named
     * asset.
     */
    public static SliderScope ofConnections(
            Collection<String> gridConnectionIds,
            String solarSliderGcId,
            String windSliderGcId,
            String batterySliderGcId
    ) {
        return new SliderScope(
                new LinkedHashSet<>(gridConnectionIds),
                solarSliderGcId,
                windSliderGcId,
                batterySliderGcId
        );
    }

    /**
     * Is this the whole model, rather than a subset of it?
     */
    public boolean isWholeModel() {
        return this.memberIds == null;
    }

    /**
     * The ids this scope is limited to, empty for the whole model.
     */
    public Set<String> memberIds() {
        return this.memberIds == null ? Set.of() : Set.copyOf(this.memberIds);
    }

    // ------------------------------------------------------------------ the getters, with a membership test
    /**
     * {@code f_getActiveSliderGridConnections_houses}.
     */
    public List<GCHouse> activeHouses(EnergyModel em) {
        return inScope(getActiveHouses(em));
    }

    /**
     * {@code f_getAllSliderGridConnections_houses} — active and paused alike.
     */
    public List<GCHouse> allHouses(EnergyModel em) {
        return inScope(getAllHouses(em));
    }

    /**
     * {@code f_getActiveSliderGridConnections_utilities}.
     */
    public List<GCUtility> activeCompanies(EnergyModel em) {
        return inScope(getActiveCompanies(em));
    }

    /**
     * {@code f_getAllSliderGridConnections_utilities}.
     */
    public List<GCUtility> allCompanies(EnergyModel em) {
        return inScope(getAllCompanies(em));
    }

    /**
     * {@code f_getAllSliderGridConnections_chargers} — the whole charger pool in scope, active and paused.
     */
    public List<GCPublicCharger> allPublicChargers(EnergyModel em) {
        return inScope(getAllPublicChargers(em));
    }

    /**
     * {@code f_getAllSliderGridConnections_production} — what the collective solar and wind sliders count as
     * ALREADY STANDING before they add anything.
     */
    public List<GCEnergyProduction> allEnergyProductionSites(EnergyModel em) {
        return inScope(getAllEnergyProductionSites(em));
    }

    /**
     * {@code f_getAllSliderGridConnections_gridBatteries}, the same role for the battery slider.
     */
    public List<GCGridBattery> allGridBatteries(EnergyModel em) {
        return inScope(getAllGridBatteries(em));
    }

    // ------------------------------------------------------------------ the collective connections
    /**
     * The collective solar/wind/battery connection this scope's sliders drive, or {@code null} when the
     * dataset does not carry it. Resolved over ALL production sites rather than the scope's, because the
     * hub's own synthetic connection is not one of the members a user picked.
     */
    public GCEnergyProduction solarSliderGc(EnergyModel em) {
        return byId(getAllEnergyProductionSites(em), this.solarSliderGcId);
    }

    public GCEnergyProduction windSliderGc(EnergyModel em) {
        return byId(getAllEnergyProductionSites(em), this.windSliderGcId);
    }

    public GCGridBattery batterySliderGc(EnergyModel em) {
        return byId(getAllGridBatteries(em), this.batterySliderGcId);
    }

    /**
     * Solar and wind together, the pair the collective curtailment checkbox toggles. Never holds a null.
     */
    public List<GCEnergyProduction> solarAndWindSliderGcs(EnergyModel em) {
        List<GCEnergyProduction> out = new ArrayList<>();
        GCEnergyProduction solar = solarSliderGc(em);
        GCEnergyProduction wind = windSliderGc(em);
        if (solar != null) {
            out.add(solar);
        }
        if (wind != null) {
            out.add(wind);
        }
        return out;
    }

    public String solarSliderGcId() {
        return this.solarSliderGcId;
    }

    public String windSliderGcId() {
        return this.windSliderGcId;
    }

    public String batterySliderGcId() {
        return this.batterySliderGcId;
    }

    // ------------------------------------------------------------------ helpers
    private <T extends GridConnection> List<T> inScope(List<T> gridConnections) {
        if (this.memberIds == null) {
            return gridConnections;
        }
        List<T> out = new ArrayList<>();
        for (T gc : gridConnections) {
            if (this.memberIds.contains(gc.p_gridConnectionID)) {
                out.add(gc);
            }
        }
        return out;
    }

    private static <T extends GridConnection> T byId(List<T> gridConnections, String gridConnectionID) {
        for (T gc : gridConnections) {
            if (gridConnectionID.equals(gc.p_gridConnectionID)) {
                return gc;
            }
        }
        return null;
    }
}
