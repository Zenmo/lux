package energy.lux.uiservices.engineinterfaces.electricity.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;
import static java.lang.Math.max;

public class HouseholdPVSlider implements I_InputDefImplementation {

    // TODO: Check the assumption for amount of PV per house and include it in description.

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen zonnepanelen op hun dak heeft liggen. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes has solar panels on their roof. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                ElectricitySliderIds.HOUSEHOLD_ROOFTOP_PV_PCT,
                "Huizen met PV",
                "Homes with PV",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> housePV_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setPVSystemHouses(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedPVHouses
                ),
                null
        );
    }

    // Reader
    public static double housePV_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) {
            return 0;
        }
        int withPV = (int) houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .count();
        return 100.0 * withPV / nb;
    }

    // Effect
    public static void setPVSystemHouses(
            EnergyModel em,
            double PV_pct,
            List<GCHouse> gcList,
            List<GCHouse> orderedPVSystemsHouses
    ) {
        ArrayList<GCHouse> houses =
                new ArrayList<GCHouse>(orderedPVSystemsHouses.stream().filter(gcList::contains).toList());
        int nbHouses = houses.size();
        // AnyLogic count(coll, pred) -> stream count (identical semantics; count() is not in the compat shim).
        int nbHousesWithPV = (int) houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .count();
        int nbHousesWithPVGoal = roundToInt(PV_pct / 100.0 * nbHouses);
        while (nbHousesWithPVGoal < nbHousesWithPV) {
            // remove excess PV systems
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ));
            J_EA pvAsset = findFirst(house.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
            if (pvAsset != null) {
                pvAsset.removeEnergyAsset();
                houses.remove(house);
                orderedPVSystemsHouses.remove(house);
                orderedPVSystemsHouses.add(0, house);
                nbHousesWithPV--;

                if (house.p_batteryAsset != null) {
                    house.p_batteryAsset.removeEnergyAsset();
                    house.f_removeExternalAssetManagement(I_BatteryManagement.class);
                }
            }
            // (stripped traceln: "cant find PV asset in house that should have PV asset")
        }

        while (nbHousesWithPVGoal > nbHousesWithPV) {
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ) == false);
            if (house == null) {
                // (stripped traceln: "No gridconnection without PV panels found")
                break;
            } else {
                String assetName = "Rooftop PV";
                double installedPVCapacity_kW = house.v_liveAssetsMetaData.PVPotential_kW;
                // Compensate for pt if it is present
                if (house.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)) {
                    // For now just 1 panel
                    installedPVCapacity_kW = max(
                            0,
                            installedPVCapacity_kW - em.avgc_data.avgPTPanelSize_m2() * em.avgc_data.avgPVPower_kWpm2()
                    );
                }
                J_ProfilePointer profilePointer =
                        getPVTProfilePointer(em, house.v_liveAssetsMetaData.PVOrientation, house.p_gridConnectionID);
                new J_EAProduction(
                        house,
                        OL_EnergyAssetType.PHOTOVOLTAIC,
                        assetName,
                        OL_EnergyCarriers.ELECTRICITY,
                        installedPVCapacity_kW,
                        em.p_timeParameters,
                        profilePointer
                );
                houses.remove(house);
                orderedPVSystemsHouses.remove(house);
                orderedPVSystemsHouses.add(0, house);
                nbHousesWithPV++;
            }
        }
    }

    static J_ProfilePointer getPVTProfilePointer(
            EnergyModel em,
            OL_PVOrientation pvtOrientation,
            String gridConnectionID
    ) {
        J_ProfilePointer profilePointer = null;

        switch (pvtOrientation) {
            case EASTWEST:
                profilePointer = em.pp_PVProduction15DegEastWest_fr;
                break;
            case SOUTH:
                profilePointer = em.pp_PVProduction35DegSouth_fr;
                break;
            case CUSTOM:
                profilePointer = em.f_findProfile("GC: " + gridConnectionID + " custom pv profile");
                if (profilePointer == null) {
                    throw new RuntimeException("Can't find custom profile pointer for GC with custom orientation.");
                }
                break;
        }

        return profilePointer;
    }
}
