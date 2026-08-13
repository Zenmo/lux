package energy.lux.loader.gridconnectionbuilders;

import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The solar-park GridConnection branch of the loader, extracted from {@link HeadlessLoader}: one
 * {@link GCEnergyProduction} per SOLARFARMS row (deduped by gc_id) with its PV production asset.
 *
 * <p>The shared machinery (capacity convention, owner dedupe, the PV asset attach) stays on the loader and is
 * reached through the {@link #loader} back-reference, so the ported body keeps its original semantics and its
 * AnyLogic line references.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class SolarParkBuilder {

    private final HeadlessLoader loader;

    public SolarParkBuilder(HeadlessLoader loader) {
        this.loader = loader;
    }

    /** f_createSolarParks (Functions.java:251): EnergyProductionSites, dedupe by gc_id, PV asset attach. */
    public void f_createSolarParks() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_solarFields = new ArrayList<>();
        for (SolarfarmData d : loader.solarfarmsInSubScope(loader.db.c_solarfarm_data)) {
            if (existing_solarFields.contains(d.gc_id())) continue; // else-branch is GIS-only (omitted)
            GCEnergyProduction solarpark = loader.energyModel.add_EnergyProductionSites();
            solarpark.energyModel = loader.energyModel;
            solarpark.onCreate();  // registers into c_gridConnections + sets ELECTRICITY carriers
            solarpark.p_gridConnectionID = d.gc_id();
            solarpark.p_address = new J_Address(d.streetname(), d.house_number(), d.house_letter(),
                    d.house_addition(), d.postalcode(), d.city());
            solarpark.p_isSliderGC = d.isSliderGC();
            loader.setProductionCapacities(solarpark, d.connection_capacity_kw(),
                    d.contracted_feed_in_capacity_kw(), d.contracted_delivery_capacity_kw());
            solarpark.p_ownerID = d.owner_id();
            solarpark.p_parentNodeElectricID = d.gridnode_id();
            solarpark.v_isActive = d.initially_active();
            // Node-profile guard in source is `!= INCLUDE_PV || != NET_LOAD` which is ALWAYS true (faithful):
            // PV is always attached. Orientation falls back to the AVGC default when the row's is null.
            OL_PVOrientation pvOrientation = d.orientation() != null ? d.orientation() : loader.avgc_data.p_defaultPVOrientation;
            loader.energyAssetCreator.f_addPVProductionAsset(solarpark, "Solar farm", d.capacity_electric_kw(), pvOrientation);
            solarpark.p_owner = loader.resolveOwner(d.owner_id(), existing_actors);
            existing_solarFields.add(solarpark.p_gridConnectionID);
        }
    }
}
