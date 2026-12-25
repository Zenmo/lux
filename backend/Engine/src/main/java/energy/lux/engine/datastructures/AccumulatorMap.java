package energy.lux.engine.datastructures;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.io.*;
import java.util.*;

//import zeroPackage.Accumulator;

/**
 * AccumulatorMap
 */
@JsonIgnoreType
public class AccumulatorMap<E extends Enum<E>> implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private Accumulator[] accumulatorArray;
    private final EnumSet<E> enumSet;
    private final Class<E> enumClass;

    // private Accumulator[] accumulatorArray = new
    // Accumulator[OL_EnergyCarriers.values().length]; // Use array with size of all possible
    // energyCarriers; more than strictly needed but memory footprint is negligable anyway.;
    // private EnumSet<OL_EnergyCarriers> energyCarrierList = EnumSet.noneOf(OL_EnergyCarriers.class);
    public AccumulatorMap(Class<E> enumClass) {
        this.enumClass = enumClass;
        this.enumSet = EnumSet.noneOf(enumClass);
        this.accumulatorArray = new Accumulator[enumClass.getEnumConstants().length];
    }

    public void createEmptyAccumulators(
            EnumSet<E> selectedFlows,
            boolean hasTimeSeries,
            double signalResolution_h,
            double duration_h
    ) {
        this.clear();
        for (E key : selectedFlows) {
            this.put(key, new Accumulator(hasTimeSeries, signalResolution_h, duration_h));
        }
    }

    public AccumulatorMap getClone() {
        AccumulatorMap accumulatorMap = new AccumulatorMap(enumClass);
        for (var key : this.enumSet) {
            accumulatorMap.put(key, accumulatorArray[key.ordinal()].getClone());
        }
        return accumulatorMap;
    }

    public Accumulator get(E key) {
        return accumulatorArray[key.ordinal()];
    }

    public void put(E key, Accumulator accumulator) {
        accumulatorArray[key.ordinal()] = accumulator;
        enumSet.add(key);
    }

    public Set<E> keySet() {
        return enumSet;
    }

    public double totalIntegral_MWh() {
        return this.totalIntegral_kWh() / 1000;
    }

    public double totalIntegralPositive_kWh() {
        double totalIntegralPositive_kWh = 0.0;
        for (var key : enumSet) {
            totalIntegralPositive_kWh += accumulatorArray[key.ordinal()].getIntegralPositive_kWh();
        }
        return totalIntegralPositive_kWh;
    }

    public double totalIntegralPositive_MWh() {
        return this.totalIntegralPositive_kWh() / 1000;
    }

    public double totalIntegralNegative_kWh() {
        double totalIntegralNegative_kWh = 0.0;
        for (var key : enumSet) {
            totalIntegralNegative_kWh += accumulatorArray[key.ordinal()].getIntegralNegative_kWh();
        }
        return totalIntegralNegative_kWh;
    }

    public double totalIntegralNegative_MWh() {
        return this.totalIntegralNegative_kWh() / 1000;
    }

    public void clear() {
        accumulatorArray = new Accumulator[this.enumClass.getEnumConstants().length];
        enumSet.clear();
    }

    public void reset() {
        for (var key : enumSet) {
            accumulatorArray[key.ordinal()].reset();
        }
    }

    public AccumulatorMap<E> add(AccumulatorMap<E> accumulatorMap) {
        for (var key : accumulatorMap.enumSet) {
            if (!this.enumSet.contains(key)) {
                // make a new one?
                traceln("this enumSet: " + this.enumSet);
                traceln("other enumSet: " + accumulatorMap.enumSet);
                throw new RuntimeException("Tried to add two AccumulatorMaps without matching keys.");
            }
            this.get(key).add(accumulatorMap.get(key));
        }
        return this;
    }

    public AccumulatorMap<E> subtract(AccumulatorMap<E> accumulatorMap) {
        for (var key : accumulatorMap.enumSet) {
            if (!this.enumSet.contains(key)) {
                // make a new one?
                throw new RuntimeException("Tried to subtract two AccumulatorMaps without matching keys.");
            }
            this.get(key).subtract(accumulatorMap.get(key));
        }
        return this;
    }

    public DataSetMap getDataSetMap(double startTime_h) {
        DataSetMap dataSetMap = new DataSetMap(this.enumClass);
        for (var key : this.enumSet) {
            dataSetMap.put(key, this.get(key).getDataSet(startTime_h));
        }
        return dataSetMap;
    }

    public DataSetMap getDataSetMap(double startTime_h, double dataSetSignalResolution_h) {
        DataSetMap dataSetMap = new DataSetMap(this.enumClass);
        for (var key : this.enumSet) {
            dataSetMap.put(key, this.get(key).getDataSet(startTime_h, dataSetSignalResolution_h));
        }
        return dataSetMap;
    }

    public String toString() {
        if (this.accumulatorArray.length == 0) {
            return "{}";
        }
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append('{');
        for (E key : this.enumSet) {
            Accumulator accumulator = this.get(key);
            // double value = this.get(key);
            if (accumulator.getIntegral_kWh() == 0.0) {
                continue;
            }

            stringBuilder.append(key);
            stringBuilder.append(" ");
            stringBuilder.append(accumulator.toString());
            // stringBuilder.append(" = ");
            // stringBuilder.append(value);
            stringBuilder.append(", ");
        }
        // stringBuilder.delete(stringBuilder.length()-2, stringBuilder.length());
        stringBuilder.append('}');
        return stringBuilder.toString();
    }

    /*
  public double totalSum() {
  	double totalSum = 0.0;
  	for (var EC : energyCarrierList) {
  		totalSum += accumulatorArray[key.ordinal()].getSum();
  	}
  	return totalSum;
  }
  */
    public double totalIntegral_kWh() {
        double totalIntegral_kWh = 0.0;
        for (var key : enumSet) {
            totalIntegral_kWh += accumulatorArray[key.ordinal()].getIntegral_kWh();
        }
        return totalIntegral_kWh;
    }
}
