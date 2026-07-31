package energy.lux.Loader;

import energy.lux.Engine.OptionLists.OL_GridConnectionEnergyLabel;
import energy.lux.Engine.OptionLists.OL_GridConnectionInsulationLabel;
import energy.lux.Engine.OptionLists.OL_GridConnectionHeatingType;
import energy.lux.Engine.OptionLists.OL_HouseholdCookingMethod;

/**
 * Minimal faithful port of the loader-repo {@code _alp/Classes/Class.J_PBLUtil.java} — <b>only</b> the string
 * enum-mappers the residential BUILDINGS builder ({@code f_buildingRecordBuilder}, LUX_Demo_Woonwijk.alp:232-284)
 * uses for houses: {@code energy_label}, {@code insulation_label}, {@code cooking_type}, {@code heating_type}.
 *
 * <p>The PBL lookup-table helpers (construction-period options, regression population, TNO surface code,
 * dwelling/ownership options, worst-label logic) are <b>deferred with the PBL path</b>: Woonwijk hardcodes
 * {@code use_pbl_data=false} in the builder, so none of the PBL-object branches run. The five methods here are
 * copied verbatim (bug-for-bug) from the source.
 */
final class J_PBLUtil {

    private J_PBLUtil() {}

    /** Source J_PBLUtil.java:7 — null/"" -> UNKNOWN, else valueOf. */
    static OL_HouseholdCookingMethod getPBLCookingTypeOptionFromPBLData(String value) {
        if (value == null || value.equals("")) {
            return OL_HouseholdCookingMethod.UNKNOWN;
        } else {
            return OL_HouseholdCookingMethod.valueOf(value);
        }
    }

    /** Source J_PBLUtil.java:68 — null/"x"/"" -> UNKNOWN, "A+*" -> A (A+/A++/... collapse to A), else valueOf. */
    static OL_GridConnectionEnergyLabel getEnergyLabelOption(String energyLabel) {
        if (energyLabel == null || energyLabel.equals("x") || energyLabel.equals("")) {
            return OL_GridConnectionEnergyLabel.UNKNOWN;
        } else if (energyLabel.startsWith("A+")) { // For now all A+, A++, etc. are converted into A
            return OL_GridConnectionEnergyLabel.A;
        } else {
            return OL_GridConnectionEnergyLabel.valueOf(energyLabel);
        }
    }

    /** Source J_PBLUtil.java:134 — insulation label = energy label of the same string, mapped across enums. */
    static OL_GridConnectionInsulationLabel getInsulationLabelOption(String insulationLabel) {
        return convertEnergyToInsulationLabel(getEnergyLabelOption(insulationLabel));
    }

    /** Source J_PBLUtil.java:80 — worst (lowest) of two insulation labels, via the energy-label logic. Used by
     *  the ZORM survey path (f_createSurveyCompanies_Zorm) to fold each building's label into the GC. */
    static OL_GridConnectionInsulationLabel getWorstInsulationLabel(OL_GridConnectionInsulationLabel insulationLabel_1, OL_GridConnectionInsulationLabel insulationLabel_2) {
        return convertEnergyToInsulationLabel(getWorstEnergyLabel(convertInsulationToEnergyLabel(insulationLabel_1), convertInsulationToEnergyLabel(insulationLabel_2)));
    }

    /** Source J_PBLUtil.java:84 — worst (lowest) of two energy labels. Ported VERBATIM incl. the faithful bugs in
     *  the D/E/F branches ({@code != E || != F || != G} is always true — so D/E/F short-circuit to themselves). */
    static OL_GridConnectionEnergyLabel getWorstEnergyLabel(OL_GridConnectionEnergyLabel energyLabel_1, OL_GridConnectionEnergyLabel energyLabel_2) {
        energyLabel_1 = energyLabel_1 != null ? energyLabel_1 : OL_GridConnectionEnergyLabel.UNKNOWN;
        energyLabel_2 = energyLabel_2 != null ? energyLabel_2 : OL_GridConnectionEnergyLabel.UNKNOWN;

        //Find the lowest energy label in the building
        if (energyLabel_1 != OL_GridConnectionEnergyLabel.NONE && energyLabel_2 != OL_GridConnectionEnergyLabel.NONE) {
            switch (energyLabel_2) {
                case A:
                    if (energyLabel_1 == OL_GridConnectionEnergyLabel.UNKNOWN) {
                        return OL_GridConnectionEnergyLabel.A;
                    }
                    break;
                case B:
                    if (energyLabel_1 == OL_GridConnectionEnergyLabel.UNKNOWN || energyLabel_1 == OL_GridConnectionEnergyLabel.A) {
                        return OL_GridConnectionEnergyLabel.B;
                    }
                    break;
                case C:
                    if (energyLabel_1 == OL_GridConnectionEnergyLabel.UNKNOWN || energyLabel_1 == OL_GridConnectionEnergyLabel.B
                            || energyLabel_1 == OL_GridConnectionEnergyLabel.C) {
                        return OL_GridConnectionEnergyLabel.C;
                    }
                    break;
                case D:
                    if (energyLabel_1 != OL_GridConnectionEnergyLabel.E || energyLabel_1 != OL_GridConnectionEnergyLabel.F
                            || energyLabel_1 != OL_GridConnectionEnergyLabel.G) {
                        return OL_GridConnectionEnergyLabel.D;
                    }
                    break;
                case E:
                    if (energyLabel_1 != OL_GridConnectionEnergyLabel.F || energyLabel_1 != OL_GridConnectionEnergyLabel.G) {
                        return OL_GridConnectionEnergyLabel.E;
                    }
                    break;
                case F:
                    if (energyLabel_1 != OL_GridConnectionEnergyLabel.G) {
                        return OL_GridConnectionEnergyLabel.F;
                    }
                    break;
                case G:
                    return OL_GridConnectionEnergyLabel.G;
            }
            return energyLabel_1;
        } else {
            return OL_GridConnectionEnergyLabel.NONE;
        }
    }

    /** Source J_PBLUtil.java:178 — enum-name-preserving map (A<->A ... NONE<->NONE, UNKNOWN<->UNKNOWN). */
    static OL_GridConnectionEnergyLabel convertInsulationToEnergyLabel(OL_GridConnectionInsulationLabel insulationLabel) {
        return insulationLabel != null ? OL_GridConnectionEnergyLabel.valueOf(insulationLabel.toString()) : null;
    }

    /** Source J_PBLUtil.java:161 — PBL heating string -> heating type. Woonwijk data is all "HR" -> GAS_BURNER. */
    static OL_GridConnectionHeatingType getHeatingTypeOptionFromPBLData(String PBLHeatingTypeString) {
        if (PBLHeatingTypeString == null || PBLHeatingTypeString.equals("")) { return OL_GridConnectionHeatingType.UNKNOWN; }
        if (PBLHeatingTypeString.equals("HR")) { return OL_GridConnectionHeatingType.GAS_BURNER; }
        if (PBLHeatingTypeString.equals("gebiedsoptie")) { return OL_GridConnectionHeatingType.UNKNOWN; }
        if (PBLHeatingTypeString.equals("Pellet")) { return OL_GridConnectionHeatingType.UNKNOWN; }
        if (PBLHeatingTypeString.contains("WP")) { return OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP; } // eWP_lw (lucht water), of eWP_ww (water water)
        com.anylogic.engine.Utilities.traceln("Unknown PBL heating string (" + PBLHeatingTypeString + ") found! Converted into UNKNOWN heating type.");
        return OL_GridConnectionHeatingType.UNKNOWN;
    }

    /** Source J_PBLUtil.java:181 — enum-name-preserving map (A<->A, ... G<->G, NONE<->NONE, UNKNOWN<->UNKNOWN). */
    static OL_GridConnectionInsulationLabel convertEnergyToInsulationLabel(OL_GridConnectionEnergyLabel energyLabel) {
        return energyLabel != null ? OL_GridConnectionInsulationLabel.valueOf(energyLabel.toString()) : null;
    }
}
