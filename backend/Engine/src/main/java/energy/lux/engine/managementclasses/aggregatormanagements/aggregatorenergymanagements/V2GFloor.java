package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

/**
 * The floor V2G discharges an EV to, once the obligation pass has charged what ElectricVehicleChargingRequirement asks: the
 * required state of charge, and the V2G minimum while plugged in.
 */
final class V2GFloor {
    private V2GFloor() {}

    /**
     * Where the obligation pass could not reach the floor, because the EV came home emptier than the minimum or a
     * trip asks more than the time before it can charge, the floor follows the state of charge instead: V2G may not
     * discharge there, and does not have to charge.
     */
    static double[] afterObligation(
            boolean[] pluggedIn,
            double[] requiredStateOfCharge_kWh,
            double minimumStateOfCharge_kWh,
            double[] stateOfChargeAfterObligation_kWh
    ) {
        double[] floor_kWh = new double[pluggedIn.length];
        for (int i = 0; i < floor_kWh.length; i++) {
            double wanted_kWh = pluggedIn[i] ? Math.max(minimumStateOfCharge_kWh, requiredStateOfCharge_kWh[i]) : requiredStateOfCharge_kWh[i];
            floor_kWh[i] = Math.max(0, Math.min(wanted_kWh, stateOfChargeAfterObligation_kWh[i]));
        }
        return floor_kWh;
    }
}
