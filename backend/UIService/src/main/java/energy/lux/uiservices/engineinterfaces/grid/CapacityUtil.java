package energy.lux.uiservices.engineinterfaces.grid;

import energy.lux.engine.gridconnections.GridConnection;

public class CapacityUtil {

    public static final String DELIVERY = "DELIVERY";
    public static final String FEEDIN = "FEEDIN";
    public static final String PHYSICAL = "PHYSICAL";

    // Reader
    public static double GCCapacity_kW(GridConnection gc, String type) {
        return switch (type) {
            case DELIVERY -> gc.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW();
            case FEEDIN -> gc.v_liveConnectionMetaData.getDefaultContractedFeedinCapacity_kW();
            case PHYSICAL -> gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
            default -> throw new IllegalArgumentException("unknown capacity type: "
                    + type
                    + " (use DELIVERY|FEEDIN|PHYSICAL)");
        };
    }

    // RangeReader
    public static double[] GCCapacityRange_kW(GridConnection gc) {
        double min = 0;
        double max = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        return new double[] {min, max};
    }

    // Effect
    public static void setGCCapacity_kW(GridConnection gc, double setGridConnectionCapacity_kW, String type) {
        double contractedDeliveryCapacity_kW = gc.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW();
        double contractedFeedinCapacity_kW = gc.v_liveConnectionMetaData.getDefaultContractedFeedinCapacity_kW();
        double physicalCapacity_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        switch (type) {
            case DELIVERY:
                contractedDeliveryCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case FEEDIN:
                contractedFeedinCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case PHYSICAL:
                physicalCapacity_kW = setGridConnectionCapacity_kW;
                contractedDeliveryCapacity_kW = Math.min(contractedDeliveryCapacity_kW, physicalCapacity_kW);
                contractedFeedinCapacity_kW = Math.min(contractedFeedinCapacity_kW, physicalCapacity_kW);
                break;
            default:
                throw new IllegalArgumentException("unknown capacity type: "
                        + type
                        + " (use DELIVERY|FEEDIN|PHYSICAL)");
        }

        gc.v_liveConnectionMetaData.setCapacities_kW(
                contractedDeliveryCapacity_kW,
                contractedFeedinCapacity_kW,
                physicalCapacity_kW
        );
    }
}
