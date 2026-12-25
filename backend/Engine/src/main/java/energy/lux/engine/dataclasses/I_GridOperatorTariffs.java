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
    public double getPhysicalCapacityCost_eurpyr(ConnectionMetaData connectionMetaData);

    public double getContractCapacityFixedCost_eurpyr(ConnectionMetaData connectionMetaData);

    public double getContractCapacityPrice_eurpkWpyr(ConnectionMetaData connectionMetaData);

    public double getTransportFixedCost_eurpyr(ConnectionMetaData connectionMetaData);

    public double getTransportPrice_eurpkWh(ConnectionMetaData connectionMetaData);

    public double getMonthlyPeakPrice_eurpkWpmonth(ConnectionMetaData connectionMetaData);

    public default double getContractCapacityCharged_kW(ConnectionMetaData connectionMetaData) {
        if (connectionMetaData.getContractedDeliveryCapacity_kW() > 0) {
            return connectionMetaData.getContractedDeliveryCapacity_kW();
        }
        return 0.0;
    }
}
