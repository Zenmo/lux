package energy.lux.engine.datastructures;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.utils.LUXMath;
import java.io.*;
import java.util.*;

/**
 * FlowsMap
 */
@JsonIgnoreType
public class FlowsMap implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private double[] valuesArray = new double[OL_EnergyCarriers.values().length];
    // Use array with size of all possible energyCarriers; more than strictly
    // needed but memory footprint is negligable anyway.;
    private EnumSet<OL_EnergyCarriers> energyCarrierList = EnumSet.noneOf(OL_EnergyCarriers.class);

    /**
     * Default constructor
     */
    public FlowsMap() {
    }

    public final double get(OL_EnergyCarriers key) {
        return valuesArray[key.ordinal()];
    }

    public final void put(OL_EnergyCarriers key, double value) {
        valuesArray[key.ordinal()] = value;
        energyCarrierList.add(key);
    }

    public final void clear() {
        energyCarrierList.clear();
        Arrays.fill(valuesArray, 0.0);
        /*for(int i=0; i<valuesArray.length; i++) {
    	valuesArray[i]=0.0;
    }*/
    }

    public final FlowsMap removeFlows(FlowsMap f) {
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            // this.valuesArray[i]=this.valuesArray[i]+f.valuesArray[i];
            this.valuesArray[i] -= f.valuesArray[i];
        }
        this.energyCarrierList.addAll(f.energyCarrierList);
        return this;
    }

    public final FlowsMap addFlow(OL_EnergyCarriers key, double value) {
        energyCarrierList.add(key);
        this.valuesArray[key.ordinal()] += value;
        // double currentValue = this.get(key);
        // this.put(key, currentValue + value);
        return this;
    }

    public final FlowsMap cloneMap(FlowsMap flowMap) {
        // this.clear();
        // this.addFlows(flowMap);
        // Custom 'addflows' version that doesn't add, just 'copies'. Might be faster?
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            this.valuesArray[i] = flowMap.valuesArray[i];
        }
        // this.energyCarrierList = flowMap.energyCarrierList.clone(); // This or first clear list and
        // then addAll? Which is faster?
        this.energyCarrierList.clear();
        this.energyCarrierList.addAll(flowMap.energyCarrierList);
        return this;
    }

    public double totalSum() {
        return LUXMath.sumArray(valuesArray);
    }

    public final EnumSet<OL_EnergyCarriers> keySet() {
        return energyCarrierList;
    }

    public String toString() {
        if (this.energyCarrierList.size() == 0) {
            return "{}";
        }
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append('{');
        for (OL_EnergyCarriers key : this.energyCarrierList) {
            double value = this.get(key);
            stringBuilder.append(key);
            stringBuilder.append(" = ");
            stringBuilder.append(value);
            stringBuilder.append("\n ");
        }
        stringBuilder.delete(stringBuilder.length() - 2, stringBuilder.length());
        stringBuilder.append('}');
        return stringBuilder.toString();
    }

    // public FlowsMap addFlows( FlowsMap f) {
    public final FlowsMap addFlowsSlow(FlowsMap f) {
        for (OL_EnergyCarriers key : f.energyCarrierList) {
            this.addFlow(key, f.get(key));
        }
        return this;
    }

    // public FlowsMap addToExistingFlows( FlowsMap f) {
    public final FlowsMap addFlows(FlowsMap f) {
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            // this.valuesArray[i]=this.valuesArray[i]+f.valuesArray[i];
            this.valuesArray[i] += f.valuesArray[i];
        }
        this.energyCarrierList.addAll(f.energyCarrierList);
        return this;
    }
}
