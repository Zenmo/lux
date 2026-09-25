package energy.lux.uiservices.inputs;

import energy.lux.uiservices.CustomCoop;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.*;

public final class EnergyHubInputs {
    public String configure(EnergyModel em, Collection<String> requestedIds) {
        Map<String, GridConnection> byId = new LinkedHashMap<>();
        for (GridConnection gc : em.f_getAllGridConnections()) {
            byId.put(gc.p_gridConnectionID, gc);
        }
        List<String> members = new ArrayList<>();
        int companies = 0;
        for (String id : new LinkedHashSet<>(requestedIds)) {
            GridConnection gc = byId.get(id);
            if (gc == null) {
                throw new IllegalArgumentException("unknown gridConnection: " + id);
            }
            if (gc instanceof GCHouse) {
                throw new IllegalArgumentException("a house cannot be part of an energy hub: " + id);
            }
            if (gc instanceof GCUtility) {
                companies++;
            }
            members.add(id);
        }
        if (members.size() < 2) {
            throw new IllegalArgumentException("an energy hub needs at least 2 grid connections, got "
                    + members.size());
        }
        if (companies == 0) {
            throw new IllegalArgumentException("an energy hub needs at least 1 company");
        }
        List<String> assets = new ArrayList<>();
        addAsset(assets, byId.keySet(), EHUB_SOLAR_SLIDER_GC_ID, members);
        addAsset(assets, byId.keySet(), EHUB_WIND_SLIDER_GC_ID, members);
        addAsset(assets, byId.keySet(), EHUB_BATTERY_SLIDER_GC_ID, members);

        ArrayList<GridConnection> selected = new ArrayList<>();
        for (String id : members) {
            selected.add(byId.get(id));
        }
        ArrayList<GridConnection> sliderConnections = new ArrayList<>();
        for (String id : assets) {
            sliderConnections.add(byId.get(id));
        }
        EnergyCoop coop = em.f_addEnergyCoop(selected, em.p_timeParameters, CustomCoop.ACTOR_ID);
        if (!sliderConnections.isEmpty()) {
            coop.f_addMemberGCs(sliderConnections, em.p_timeParameters);
        }
        return coop.p_uid;
    }

    public static EnergyCoop getCoopByUid(EnergyModel em, String coopId) {
        if (coopId == null) {
            return null;
        }
        return findFirst(em.pop_energyCoops, c -> coopId.equals(c.p_uid));
    }

    private static void addAsset(
            List<String> assets,
            Collection<String> known,
            String loaderAssetId,
            List<String> memberIds
    ) {
        if (known.contains(loaderAssetId) && !memberIds.contains(loaderAssetId)) {
            assets.add(loaderAssetId);
        }
    }
}
