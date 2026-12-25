package energy.lux.engine.datastructures;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.utils.LUXMath;
import java.io.*;
import java.util.*;

/**
 * ValueMap
 */
@JsonIgnoreType
public class ValueMap<E extends Enum<E>> implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    //
    private final EnumSet<E> enumSet;
    // private final Class<E> enumClass;
    private double[] valuesArray;

    // = new double[OL_AssetFlowCategories.values().length]; // Use array with size
    // of all possible energyCarriers; more than strictly needed but memory footprint
    // is negligable anyway.;
    /**
     * Default constructor
     */
    public ValueMap(Class<E> enumClass) {
        // this.enumClass = enumClass;
        this.enumSet = EnumSet.noneOf(enumClass);
        this.valuesArray = new double[enumClass.getEnumConstants().length];
    }

    public final double get(E key) {
        return valuesArray[key.ordinal()];
    }

    public final void put(E key, double value) {
        valuesArray[key.ordinal()] = value;
        enumSet.add(key);
    }

    public final void clear() {
        enumSet.clear();
        Arrays.fill(valuesArray, 0.0);
        /*for(int i=0; i<valuesArray.length; i++) {
    	valuesArray[i]=0.0;
    }*/
    }

    public final ValueMap removeFlows(ValueMap f) {
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            // this.valuesArray[i]=this.valuesArray[i]+f.valuesArray[i];
            this.valuesArray[i] -= f.valuesArray[i];
        }
        this.enumSet.addAll(f.enumSet);
        return this;
    }

    public final ValueMap addFlow(E key, double value) {
        enumSet.add(key);
        this.valuesArray[key.ordinal()] += value;
        // double currentValue = this.get(key);
        // this.put(key, currentValue + value);
        return this;
    }

    public final ValueMap cloneMap(ValueMap flowMap) {
        // this.clear();
        // this.addFlows(flowMap);
        // Custom 'addflows' version that doesn't add, just 'copies'. Might be faster?
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            this.valuesArray[i] = flowMap.valuesArray[i];
        }
        // this.flowCategories = flowMap.flowCategories.clone(); // This or first clear list and then
        // addAll? Which is faster?
        this.enumSet.clear();
        this.enumSet.addAll(flowMap.enumSet);
        return this;
    }

    public double totalSum() {
        return LUXMath.sumArray(valuesArray);
    }

    public final EnumSet<E> keySet() {
        return enumSet;
    }

    public String toString() {
        if (this.enumSet.size() == 0) {
            return "{}";
        }
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append('{');
        for (E key : this.enumSet) {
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

    // public AssetFlowsMap addToExistingFlows( AssetFlowsMap f) {
    public final ValueMap addFlows(ValueMap f) {
        int length = valuesArray.length;
        for (int i = 0; i < length; i++) {
            // this.valuesArray[i]=this.valuesArray[i]+f.valuesArray[i];
            this.valuesArray[i] += f.valuesArray[i];
        }
        this.enumSet.addAll(f.enumSet);
        return this;
    }
}
