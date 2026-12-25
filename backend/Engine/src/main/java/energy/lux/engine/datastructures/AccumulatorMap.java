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
        AccumulatorMap am = new AccumulatorMap(enumClass);
        for (var EC : this.enumSet) {
            am.put(EC, accumulatorArray[EC.ordinal()].getClone());
        }
        return am;
    }

    public Accumulator get(E key) {
        return accumulatorArray[key.ordinal()];
    }

    public void put(E key, Accumulator acc) {
        accumulatorArray[key.ordinal()] = acc;
        enumSet.add(key);
    }

    public Set<E> keySet() {
        return enumSet;
    }

    public double totalIntegral_MWh() {
        return this.totalIntegral_kWh() / 1000;
    }

    public double totalIntegralPositive_kWh() {
        double totalIntegralPos_kWh = 0.0;
        for (var EC : enumSet) {
            totalIntegralPos_kWh += accumulatorArray[EC.ordinal()].getIntegralPositive_kWh();
        }
        return totalIntegralPos_kWh;
    }

    public double totalIntegralPositive_MWh() {
        return this.totalIntegralPositive_kWh() / 1000;
    }

    public double totalIntegralNegative_kWh() {
        double totalIntegralNeg_kWh = 0.0;
        for (var EC : enumSet) {
            totalIntegralNeg_kWh += accumulatorArray[EC.ordinal()].getIntegralNegative_kWh();
        }
        return totalIntegralNeg_kWh;
    }

    public double totalIntegralNegative_MWh() {
        return this.totalIntegralNegative_kWh() / 1000;
    }

    public void clear() {
        accumulatorArray = new Accumulator[this.enumClass.getEnumConstants().length];
        enumSet.clear();
    }

    public void reset() {
        for (var EC : enumSet) {
            accumulatorArray[EC.ordinal()].reset();
        }
    }

    public AccumulatorMap<E> add(AccumulatorMap<E> accumulatorMap) {
        for (var EC : accumulatorMap.enumSet) {
            if (!this.enumSet.contains(EC)) {
                // make a new one?
                traceln("this enumSet: " + this.enumSet);
                traceln("other enumSet: " + accumulatorMap.enumSet);
                throw new RuntimeException("Tried to add two AccumulatorMaps without matching keys.");
            }
            this.get(EC).add(accumulatorMap.get(EC));
        }
        return this;
    }

    public AccumulatorMap<E> subtract(AccumulatorMap<E> accumulatorMap) {
        for (var EC : accumulatorMap.enumSet) {
            if (!this.enumSet.contains(EC)) {
                // make a new one?
                throw new RuntimeException("Tried to subtract two AccumulatorMaps without matching keys.");
            }
            this.get(EC).subtract(accumulatorMap.get(EC));
        }
        return this;
    }

    public DataSetMap getDataSetMap(double startTime_h) {
        DataSetMap dsm = new DataSetMap(this.enumClass);
        for (var EC : this.enumSet) {
            dsm.put(EC, this.get(EC).getDataSet(startTime_h));
        }
        return dsm;
    }

    public DataSetMap getDataSetMap(double startTime_h, double dataSetSignalResolution_h) {
        DataSetMap dsm = new DataSetMap(this.enumClass);
        for (var EC : this.enumSet) {
            dsm.put(EC, this.get(EC).getDataSet(startTime_h, dataSetSignalResolution_h));
        }
        return dsm;
    }

    public String toString() {
        if (this.accumulatorArray.length == 0) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        for (E key : this.enumSet) {
            Accumulator acc = this.get(key);
            // double value = this.get(key);
            if (acc.getIntegral_kWh() == 0.0) {
                continue;
            }

            sb.append(key);
            sb.append(" ");
            sb.append(acc.toString());
            // sb.append(" = ");
            // sb.append(value);
            sb.append(", ");
        }
        // sb.delete(sb.length()-2, sb.length());
        sb.append('}');
        return sb.toString();
    }

    /*
  public double totalSum() {
  	double totalSum = 0.0;
  	for (var EC : energyCarrierList) {
  		totalSum += accumulatorArray[EC.ordinal()].getSum();
  	}
  	return totalSum;
  }
  */
    public double totalIntegral_kWh() {
        double totalIntegral_kWh = 0.0;
        for (var EC : enumSet) {
            totalIntegral_kWh += accumulatorArray[EC.ordinal()].getIntegral_kWh();
        }
        return totalIntegral_kWh;
    }
}
