package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * WHICH grid connections a screen's inputs address, as a list of ids — and the one place any of them is
 * named.
 *
 * <p>The main dashboard addresses every connection the model holds; an energy hub's dashboard addresses
 * its coop ({@code UI_EnergyHub.f_initializeEnergyHubTabs} hands its own {@code UI_Tabs} the hub's
 * members where the main screen hands it the model). The hub builds its own list — see
 * {@link EnergyHubInputs#sliderConnectionIds()} — so what is left here is the area's, plus the
 * resolution both of them go through.
 *
 * <p><b>IDS cross every boundary; connections live inside.</b> A dataset produces many {@link EnergyModel}
 * instances over a session — the loaded one, then a fresh deserialized one after every scenario press —
 * and connection OBJECTS do not survive that while ids do. It is also what the wire already speaks
 * ({@code POST /values}, {@code EnergyHubState}). So a scope travels as ids and {@link #resolve} turns it
 * into connections once, at the entry point that needs them.
 *
 * <p><b>The list is ordered, and the order is a contract.</b> A scope's own collective slider connections
 * come FIRST, which is what lets {@link GridConnectionFilters#sliderSolarFarm} and its two siblings
 * answer with the right one: the loader makes a {@code Main *} set and an {@code EnergyHub *} set
 * ({@code energy.lux.loader.SliderGCBuilder}), and the area's list carries both. Putting the area's in
 * front means the area's "Zon op land" drives {@code Main solarfarm slider} while still COUNTING a farm a
 * hub built on its own connection, which is the honest picture of what stands in the area. Order matters
 * nowhere else — the effects intersect the list with {@code EnergyModel.orderedCollections}, which is
 * where asset ordering lives.
 */
public final class GridConnectionScopes {

    /**
     * The three named 0-capacity connections the loader prepends for the main screen. Their energy-hub
     * counterparts are {@code EnergyHubInputs.EHUB_*_SLIDER_GC_ID}.
     */
    public static final String MAIN_SOLAR_SLIDER_GC_ID = "Main solarfarm slider";
    public static final String MAIN_WIND_SLIDER_GC_ID = "Main windfarm slider";
    public static final String MAIN_BATTERY_SLIDER_GC_ID = "Main battery slider";

    private GridConnectionScopes() {
    }

    /**
     * Every connection this model holds, the area's own collective ones first.
     *
     * <p>Read fresh from the model rather than remembered: a connection a user draws on the map after a
     * scope was last built is inside the next one, which is what keeps the collective sliders' floor
     * honest ({@code CustomGcTest}).
     *
     * <p>Active AND paused, because several sliders address paused connections — the public-charger
     * slider switches the charger pool on and off, and a collective slider's synthetic connection is
     * paused until it is moved above zero. {@link GridConnectionFilters#active} is what the inputs that
     * want only live connections call.
     */
    public static List<String> wholeModel(EnergyModel em) {
        List<GridConnection> all = em.f_getAllGridConnections();
        List<String> ids = new ArrayList<>(all.size());
        for (GridConnection gc : all) {
            ids.add(gc.p_gridConnectionID);
        }
        return withCollectiveFirst(
                ids,
                List.of(MAIN_SOLAR_SLIDER_GC_ID, MAIN_WIND_SLIDER_GC_ID, MAIN_BATTERY_SLIDER_GC_ID)
        );
    }

    /**
     * The ids that name a collective connection moved to the front, everything else in the order it came,
     * each connection once. An id the set does not carry is skipped rather than invented — a project
     * without that connection simply serves no collective slider, which the presence gates already cover.
     */
    public static List<String> withCollectiveFirst(
            Collection<String> gridConnectionIds,
            Collection<String> collectiveIds
    ) {
        Set<String> present = new LinkedHashSet<>(gridConnectionIds);
        Set<String> out = new LinkedHashSet<>();
        for (String id : collectiveIds) {
            if (present.contains(id)) {
                out.add(id);
            }
        }
        out.addAll(present);
        return List.copyOf(out);
    }

    /**
     * Every connection the model holds, in scope order — {@link #resolve} of {@link #wholeModel}.
     *
     * <p>This is what decides WHICH inputs a project serves, once, when the catalog is built. Narrowing to
     * an energy hub later changes what those inputs read, never how many of them there are.
     */
    public static List<GridConnection> wholeModelConnections(EnergyModel em) {
        return resolve(em, wholeModel(em));
    }

    /**
     * The connections these ids name, IN THE GIVEN ORDER — the resolution every entry point does once,
     * before it hands anything to an {@link InputDef}.
     *
     * <p>An id this model does not carry is dropped rather than refused: a scope outlives the model
     * instance it was built against, and a scenario press can deserialize a model without some connection
     * a hub was configured around. The screen then simply has one member fewer, which is what
     * {@code coopIds} already does for the results column.
     */
    public static List<GridConnection> resolve(EnergyModel em, List<String> gridConnectionIds) {
        Map<String, GridConnection> byId = new LinkedHashMap<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            byId.putIfAbsent(gc.p_gridConnectionID, gc);
        }
        List<GridConnection> out = new ArrayList<>(gridConnectionIds.size());
        for (String id : gridConnectionIds) {
            GridConnection gc = byId.get(id);
            if (gc != null) {
                out.add(gc);
            }
        }
        return out;
    }
}
