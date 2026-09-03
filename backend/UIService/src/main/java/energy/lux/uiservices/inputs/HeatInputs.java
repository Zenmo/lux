package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.uiservices.catalog.SliderEffects;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class HeatInputs {


    /** f_initialHeatingSystemsOrder (Zero_Interface:526): houses-without-heatpump first, then houses-with-heatpump. */
    private static List<GridConnection> buildOrderedHeatingHouses(EnergyModel em) {
        List<GCHouse> houses = new ArrayList<>(em.Houses);
        List<GCHouse> housesWithoutHP = houses.stream()
                .filter(gc -> gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
                .collect(Collectors.toList());
        List<GridConnection> ordered = new ArrayList<>(housesWithoutHP);
        List<GCHouse> housesWithHP = new ArrayList<>(houses);
        housesWithHP.removeAll(housesWithoutHP);
        ordered.addAll(housesWithHP);
        return ordered;
    }
    private static List<GridConnection> buildOrderedHeatingCompanies(EnergyModel em) {
        List<GridConnection> ordered = new ArrayList<>();
        List<GCUtility> withHP = new ArrayList<>();
        for (GCUtility gc : em.UtilityConnections) {
            if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) withHP.add(gc);
            else ordered.add(gc);
        }
        ordered.addAll(withHP);
        return ordered;
    }


    public InputDef createHouseholdHeatPumpSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_heat_pump_pct",
                "Woningen met warmtepomp (elektrisch)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseHeatingTypePct(houses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP),
                (m, v) -> setHeatingClamped(m, houses, orderedHeatingHouses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, v),
                heatingTypeRange(houses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
        );
    }
    public InputDef createHouseholdGasBurnerSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_gas_burner_pct",
                "Woningen met gasketel",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseHeatingTypePct(houses, OL_GridConnectionHeatingType.GAS_BURNER),
                (m, v) -> setHeatingClamped(m, houses, orderedHeatingHouses, OL_GridConnectionHeatingType.GAS_BURNER, v),
                heatingTypeRange(houses, OL_GridConnectionHeatingType.GAS_BURNER)
        );
    }
    public InputDef createHouseholdHybridHeatPumpSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_hybrid_heatpump_pct",
                "Woningen met hybride warmtepomp",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseHeatingTypePct(houses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP),
                (m, v) -> setHeatingClamped(m, houses, orderedHeatingHouses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP, v),
                heatingTypeRange(houses, OL_GridConnectionHeatingType.HYBRID_HEATPUMP)
        );
    }
    public InputDef createHouseholdHTDistrictHeatingSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_ht_district_heating",
                "Woningen op warmtenet (HT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseHeatingTypePct(houses, OL_GridConnectionHeatingType.DISTRICTHEAT),
                (m, v) -> setHeatingClamped(m, houses, orderedHeatingHouses, OL_GridConnectionHeatingType.DISTRICTHEAT, v),
                heatingTypeRange(houses, OL_GridConnectionHeatingType.DISTRICTHEAT)
        );
    }
    public InputDef createHouseholdHTDistrictHeatingSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_lt_district_heating",
                "Woningen op warmtenet (LT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                m -> houseHeatingTypePct(houses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT),
                (m, v) -> setHeatingClamped(m, houses, orderedHeatingHouses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT, v),
                heatingTypeRange(houses, OL_GridConnectionHeatingType.LT_DISTRICTHEAT)
                //            "De bron kan dit type niet bouwen: f_addHeatAsset heeft geen case voor LT_DISTRICTHEAT "
                //            + "(wel voor HT-warmtenet). Deze slider verzetten zou de warmte-installatie van de "
                //            + "woningen verwijderen zonder er een terug te zetten, dus hij toont alleen het "
                //            + "huidige percentage."));
        );
    }
    public InputDef createHouseholdAircoSlider(List<GCHouse> houses) {
        return new InputDef(
                "household_airco_pct",
                "Woningen met airco",
                "wm_households",
                0,
                100,
                5,
                0,
                "%",
                InputType.SLIDER,
                m -> houseAircoPct(houses),
                (m, v) -> SliderEffects.setAircos(m, activeHouses(m), v, aircoRng),
                null
        );
    }

    // if (em.avgc_data.p_avgPTPower_kWpm2 > 0) {
    //                defs.add(new SliderDef(
    //                        "household_rooftop_pt_pct", "Woningen met zonnecollector (PT)", "wm_households",
    //                        0, 100, 1, 0, "%", SliderKind.ASSET_PERCENTAGE, null,
    //                        new LinkedHashMap<>(),
    //                        m -> housePtPct(activeHouses(m)),
    //                        (m, v) -> SliderEffects.setPTSystemHouses(m, orderedPTHouses, activeHouses(m), v)));
    //            }
}
