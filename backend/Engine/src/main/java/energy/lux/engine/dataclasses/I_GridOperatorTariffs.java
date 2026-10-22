package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public interface I_GridOperatorTariffs {
    public double getPhysicalCapacityCost_eurpyr(J_ConnectionMetaData connectionMetaData);

    public double getContractCapacityFixedCost_eurpyr(J_ConnectionMetaData connectionMetaData);

    public double getContractCapacityPrice_eurpkWpyr(J_ConnectionMetaData connectionMetaData);

    public double getTransportFixedCost_eurpyr(J_ConnectionMetaData connectionMetaData);

    public double getTransportPrice_eurpkWh(J_ConnectionMetaData connectionMetaData);

    public double getMonthlyPeakPrice_eurpkWpmonth(J_ConnectionMetaData connectionMetaData);

    public default double getContractCapacityCharged_kW(J_ConnectionMetaData connectionMetaData) {
        if (connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
            return connectionMetaData.getContractedDeliveryCapacity_kW();
        } else if (connectionMetaData.getContractedFeedinCapacity_kW() > 0) {
            return connectionMetaData.getContractedFeedinCapacity_kW();
        }
        return 0.0;
    }
}
