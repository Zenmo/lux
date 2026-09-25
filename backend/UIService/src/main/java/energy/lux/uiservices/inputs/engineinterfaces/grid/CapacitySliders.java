package energy.lux.uiservices.inputs.engineinterfaces.grid;

import energy.lux.engine.gridconnections.GridConnection;

public class CapacitySliders {

    public static final String DELIVERY = "DELIVERY";
    public static final String FEEDIN = "FEEDIN";
    /** No company control sends it; kept because the switch below accepts it. */
    public static final String PHYSICAL = "PHYSICAL";

    /**
     * {@code f_setGCCapacity(GridConnection, double, String)} (UI_company/Functions.java, ALCODESTART
     * ::1713537591117) — VERBATIM. Reads the three live capacities, replaces the one the {@code type} names and
     * writes all three back through {@code setCapacities_kW}. Bound to {@code sl_GCCapacityCompany} (DELIVERY)
     * and {@code sl_GCCapacityCompany_Feedin} (FEEDIN).
     *
     * <p>NB the getters are the SHARED-capacity-inclusive ones
     * ({@code getContractedDeliveryCapacity_kW() = own + currently shared}), exactly as in the source: with no
     * capacity-sharing contract in play the shared term is 0, so this round-trips.
     */
    public static void setGCCapacity(GridConnection GC, double setGridConnectionCapacity_kW, String type) {
        double contractedDeliveryCapacity_kW = GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double contractedFeedinCapacity_kW = GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
        double physicalCapacity_kW = GC.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        switch (type) {
            case DELIVERY:
                contractedDeliveryCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case FEEDIN:
                contractedFeedinCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case PHYSICAL:
                physicalCapacity_kW = setGridConnectionCapacity_kW;
                break;
            default:
                throw new IllegalArgumentException("unknown capacity type: "
                        + type
                        + " (use DELIVERY|FEEDIN|PHYSICAL)");
        }

        GC.v_liveConnectionMetaData.setCapacities_kW(
                contractedDeliveryCapacity_kW,
                contractedFeedinCapacity_kW,
                physicalCapacity_kW
        );
    }

}
