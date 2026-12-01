package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.dataclasses.J_AVGC_data;

/** Storage and power of one home battery. */
public record HouseholdBatterySize(double storage_kWh, double power_kW) {

    /** The lux defaults: AVGC storage, power by the AVGC capacity/power ratio. */
    public static HouseholdBatterySize fromAVGC(J_AVGC_data avgc) {
        return new HouseholdBatterySize(avgc.averageHouseholdBatteryStorageCapacity_kWh(), avgc.averageHouseholdBatteryStorageCapacity_kWh() / avgc.avgRatioBatteryCapacity_v_Power());
    }

    /** The size the ETM scenario uses (households_flexibility_p2p_electricity). */
    public static HouseholdBatterySize fromETM(ETMScenarioData etm) {
        return new HouseholdBatterySize(etm.getHouseholdBatteryStorage_kWh(), etm.getHouseholdBatteryPower_kW());
    }
}
