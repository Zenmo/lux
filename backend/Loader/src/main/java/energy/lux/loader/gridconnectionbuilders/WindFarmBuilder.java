package energy.lux.loader.gridconnectionbuilders;

import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The wind-farm GridConnection branch of the loader, extracted from {@link HeadlessLoader}: one
 * {@link GCEnergyProduction} per WINDFARMS row (deduped by gc_id) with its wind production asset.
 *
 * <p>The shared machinery (capacity convention, owner dedupe, the wind asset attach) stays on the loader and is
 * reached through the {@link #loader} back-reference, so the ported body keeps its original semantics and its
 * AnyLogic line references.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class WindFarmBuilder {

    private final HeadlessLoader loader;

    public WindFarmBuilder(HeadlessLoader loader) {
        this.loader = loader;
    }

    /** f_createWindFarms (Functions.java:559): EnergyProductionSites, dedupe by gc_id, wind asset attach. */
    public void f_createWindFarms() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_windFarms = new ArrayList<>();
        for (WindfarmData d : loader.windfarmsInSubScope(loader.db.c_windfarm_data)) {
            if (existing_windFarms.contains(d.gc_id())) continue; // extra rows for same gc_id are GIS-only
            GCEnergyProduction windfarm = loader.energyModel.add_EnergyProductionSites();
            windfarm.energyModel = loader.energyModel;
            windfarm.onCreate();
            windfarm.p_gridConnectionID = d.gc_id();
            windfarm.p_address = new J_Address(d.streetname(), d.house_number(), d.house_letter(),
                    d.house_addition(), d.postalcode(), d.city());
            windfarm.p_isSliderGC = d.isSliderGC();
            loader.setProductionCapacities(windfarm, d.connection_capacity_kw(),
                    d.contracted_feed_in_capacity_kw(), d.contracted_delivery_capacity_kw());
            windfarm.p_ownerID = d.owner_id();
            windfarm.p_parentNodeElectricID = d.gridnode_id();
            windfarm.v_isActive = d.initially_active();
            loader.energyAssetCreator.f_addWindProductionAsset(windfarm, "Windmill onshore", d.capacity_electric_kw());
            windfarm.p_owner = loader.resolveOwner(d.owner_id(), existing_actors);
            existing_windFarms.add(windfarm.p_gridConnectionID);
        }
    }
}
