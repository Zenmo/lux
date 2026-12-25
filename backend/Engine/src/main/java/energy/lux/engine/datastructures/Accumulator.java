package energy.lux.engine.datastructures;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.utils.LUXMath;
import java.util.Arrays;

/**
 * Accumulator
 */
@JsonIgnoreType
public class Accumulator {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    public boolean hasTimeSeries = false;
    private double[] timeSeries;
    private double duration_h;
    private double signalResolution_h = 0.25;
    private double timeStep_h = 0.25;
    private double sampleWeight_fr = timeStep_h / signalResolution_h;
    private int arraySize;
    private double totalEnergy_kWh = 0;
    private double totalPositiveEnergy_kWh = 0;
    private double totalNegativeEnergy_kWh = 0;
    private double maximumPower_kW = 0;
    private double minimumPower_kW = 0;
    private int numberOfStepsAdded = 0;
    private int numberOfStepsAddedThisEntry = 0;

    // Used when signal resolution is different from the timestep
    /**
     * Default constructor
     */
    public Accumulator() {
    }

    /**
     * Constructor initializing the fields
     */
    public Accumulator(boolean hasTimeSeries, double signalResolution_h, double duration_h) {
        if (signalResolution_h < this.timeStep_h) {
            throw new RuntimeException(
                    "Impossible to construct an Accumulator with Signal Resolution: "
                    + signalResolution_h
                    + " h, as it is shorter than the timestep."
            );
        }
        this.hasTimeSeries = hasTimeSeries;
        this.signalResolution_h = signalResolution_h;
        this.sampleWeight_fr = timeStep_h / signalResolution_h;
        this.duration_h = duration_h;
        this.arraySize = (int) Math.round(duration_h / signalResolution_h);
        if (hasTimeSeries) {
            // Allocate memory for timeSeries, only when timeSeries is used.
            timeSeries = new double[(int) Math.round(duration_h / signalResolution_h)];
        }
    }

    public Accumulator getClone() {
        Accumulator clonedAccumulator =
                new Accumulator(this.hasTimeSeries, this.signalResolution_h, this.duration_h);
        clonedAccumulator.sampleWeight_fr = this.sampleWeight_fr;
        if (hasTimeSeries) {
            clonedAccumulator.timeSeries = this.timeSeries.clone();
            clonedAccumulator.maximumPower_kW = Arrays.stream(this.timeSeries).max().getAsDouble();
            clonedAccumulator.minimumPower_kW = Arrays.stream(this.timeSeries).min().getAsDouble();
        } else {
            clonedAccumulator.totalEnergy_kWh = this.totalEnergy_kWh;
            clonedAccumulator.totalNegativeEnergy_kWh = this.totalNegativeEnergy_kWh;
            clonedAccumulator.totalPositiveEnergy_kWh = this.totalPositiveEnergy_kWh;
            clonedAccumulator.maximumPower_kW = this.maximumPower_kW;
            clonedAccumulator.minimumPower_kW = this.minimumPower_kW;
        }
        clonedAccumulator.numberOfStepsAdded = this.numberOfStepsAdded;
        clonedAccumulator.numberOfStepsAddedThisEntry = this.numberOfStepsAddedThisEntry;
        return clonedAccumulator;
    }

    public void setTimeStep_h(double timeStep_h) {
        this.timeStep_h = timeStep_h;
        sampleWeight_fr = timeStep_h / signalResolution_h;
    }

    public void reset() {
        totalEnergy_kWh = 0;
        totalPositiveEnergy_kWh = 0;
        totalNegativeEnergy_kWh = 0;
        numberOfStepsAdded = 0;
        maximumPower_kW = 0;
        minimumPower_kW = 0;
        if (hasTimeSeries) {
            // Allocate memory for timeSeries, only when timeSeries is used.
            timeSeries = new double[(int) Math.round(duration_h / signalResolution_h)];
        }
    }

    public void addStep(double power_kW) {
        if (hasTimeSeries) {
            // averages multiple timesteps when timeSeries has longer resolution than timestep.
            this.timeSeries[this.numberOfStepsAdded] += power_kW * this.sampleWeight_fr;
        } else {
            totalEnergy_kWh += power_kW * this.timeStep_h;
            totalPositiveEnergy_kWh += Math.max(0.0, power_kW) * this.timeStep_h;
            totalNegativeEnergy_kWh += Math.min(0.0, power_kW) * this.timeStep_h;
        }
        if (power_kW > maximumPower_kW) {
            maximumPower_kW = power_kW;
        }
        if (power_kW < minimumPower_kW) {
            minimumPower_kW = power_kW;
        }

        this.numberOfStepsAddedThisEntry++;
        if (this.numberOfStepsAddedThisEntry == roundToInt(this.signalResolution_h / this.timeStep_h)) {
            this.numberOfStepsAddedThisEntry = 0;
            this.numberOfStepsAdded++;
        }
    }

    public double getIntegral_kWh() {
        // For getting total energy when addSteps was called with power as value
        return this.getIntegral_kWh(0, this.duration_h);
    }

    public double getIntegral_kWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        if (this.hasTimeSeries) {
            if (startTime_h < 0 || endTime_h > duration_h || startTime_h > endTime_h) {
                throw new IllegalArgumentException(
                        "Impossible to get integral of this interval, start or endtime out of range"
                );
            }
            double[] interval = Arrays.copyOfRange(
                    this.timeSeries,
                    roundToInt(startTime_h / signalResolution_h),
                    roundToInt(endTime_h / signalResolution_h)
            );
            return LUXMath.sumArray(interval) * this.signalResolution_h;
        } else if (startTime_h == 0 && endTime_h == duration_h) {
            return this.totalEnergy_kWh;
        } else {
            throw new IllegalArgumentException(
                    "Impossible to get integral of this interval because no timeseries data is available"
            );
        }
    }

    public double getIntegralPositive_kWh() {
        // For getting total energy when addSteps was called with power as
        // value
        return this.getIntegralPositive_kWh(0, this.duration_h);
    }

    public double getIntegralPositive_kWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        if (this.hasTimeSeries) {
            if (startTime_h < 0 || endTime_h > duration_h || startTime_h > endTime_h) {
                throw new IllegalArgumentException(
                        "Impossible to get integral of this interval, start or endtime out of range"
                );
            }
            double[] interval = Arrays.copyOfRange(
                    this.timeSeries,
                    roundToInt(startTime_h / signalResolution_h),
                    roundToInt(endTime_h / signalResolution_h)
            );
            return LUXMath.sumArrayPositive(interval) * this.signalResolution_h;
        } else if (startTime_h == 0 && endTime_h == duration_h) {
            return this.totalPositiveEnergy_kWh;
        } else {
            throw new IllegalArgumentException(
                    "Impossible to get integral of this interval because no timeseries data is available"
            );
        }
    }

    public double getIntegralNegative_kWh() {
        // For getting total energy when addSteps was called with power as
        // value
        return this.getIntegralNegative_kWh(0, this.duration_h);
    }

    public double getIntegralNegative_kWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        if (this.hasTimeSeries) {
            if (startTime_h < 0 || endTime_h > duration_h || startTime_h > endTime_h) {
                throw new IllegalArgumentException(
                        "Impossible to get integral of this interval, start or endtime out of range"
                );
            }
            double[] interval = Arrays.copyOfRange(
                    this.timeSeries,
                    roundToInt(startTime_h / signalResolution_h),
                    roundToInt(endTime_h / signalResolution_h)
            );
            return LUXMath.sumArrayNegative(interval) * this.signalResolution_h;
        } else if (startTime_h == 0 && endTime_h == duration_h) {
            return this.totalNegativeEnergy_kWh;
        } else {
            throw new IllegalArgumentException(
                    "Impossible to get integral of this interval because no timeseries data is available"
            );
        }
    }

    public double getIntegral_MWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        return this.getIntegral_kWh(startTime_h, endTime_h) / 1000;
    }

    public double getIntegralPositive_MWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        return this.getIntegralPositive_kWh(startTime_h, endTime_h) / 1000;
    }

    public double getIntegralNegative_MWh(double startTime_h, double endTime_h) {
        // For getting total energy when addSteps was called with power as value
        return this.getIntegralNegative_kWh(startTime_h, endTime_h) / 1000;
    }

    public double getIntegral_MWh() {
        // For getting total energy when addSteps was called with power as value
        return this.getIntegral_kWh() / 1000;
    }

    public double getIntegralPositive_MWh() {
        // For getting total energy when addSteps was called with power as
        // value
        return this.getIntegralPositive_kWh() / 1000;
    }

    public double getIntegralNegative_MWh() {
        // For getting total energy when addSteps was called with power as
        // value
        return this.getIntegralNegative_kWh() / 1000;
    }

    public double[] getTimeSeries_kW() {
        if (!hasTimeSeries) {
            // Fill timeseries with constant value
            double[] temporaryTimeSeries = new double[arraySize];
            double averageValue = this.totalEnergy_kWh / this.duration_h;
            Arrays.fill(temporaryTimeSeries, averageValue);
            return temporaryTimeSeries;
        } else {
            return timeSeries;
        }
    }

    public double getMaximumPower_kW() {
        return maximumPower_kW;
    }

    public double getMinimumPower_kW() {
        return minimumPower_kW;
    }

    public double getSignalResolution_h() {
        return this.signalResolution_h;
    }

    public double getDuration() {
        return duration_h;
    }

    public Accumulator add(Accumulator accumulator) {
        if (this.hasTimeSeries && accumulator.hasTimeSeries && this.duration_h == accumulator.duration_h) {
            if (this.signalResolution_h == accumulator.signalResolution_h) {
                for (int i = 0; i < timeSeries.length; i++) {
                    this.timeSeries[i] += accumulator.timeSeries[i];
                }
                this.maximumPower_kW = Arrays.stream(this.timeSeries).max().getAsDouble();
                this.minimumPower_kW = Arrays.stream(this.timeSeries).min().getAsDouble();
            } else if (this.signalResolution_h > accumulator.signalResolution_h
                    && this.signalResolution_h % accumulator.signalResolution_h == 0) {
                // Average the smaller time step accumulator into the bigger one
                for (int i = 0; i < timeSeries.length; i++) {
                    double averageAddedValue_kW = 0;
                    int resolutionRatio = (int) (this.signalResolution_h / accumulator.signalResolution_h);
                    for (int j = 0; j < resolutionRatio; j++) {
                        int accumulatorIndex = i * resolutionRatio + j;
                        averageAddedValue_kW += accumulator.timeSeries[accumulatorIndex] / resolutionRatio;
                    }
                    this.timeSeries[i] += averageAddedValue_kW;
                }
                this.maximumPower_kW = Arrays.stream(this.timeSeries).max().getAsDouble();
                this.minimumPower_kW = Arrays.stream(this.timeSeries).min().getAsDouble();
            } else {
                throw new RuntimeException(
                        "Cannot add accumulator: resolutions must be equal or an integer multiple of each other "
                        + "where the added accumulator resolution (timestep_h) cannot be larger than the target."
                );
            }
        } else if ((!this.hasTimeSeries && !accumulator.hasTimeSeries)
                && (this.duration_h == accumulator.duration_h)
                && (this.signalResolution_h == accumulator.signalResolution_h)) {
            this.totalEnergy_kWh += accumulator.totalEnergy_kWh;
            // These values below we can not determine since we have no timeSeries (but you can still call
            // getSumPositive()...)
            this.totalPositiveEnergy_kWh = 0;
            this.totalNegativeEnergy_kWh = 0;
            this.maximumPower_kW = 0;
            this.minimumPower_kW = 0;
        } else {
            throw new RuntimeException("Impossible to add these incompatible accumulators");
        }
        return this;
    }

    public Accumulator subtract(Accumulator accumulator) {
        if (this.hasTimeSeries && accumulator.hasTimeSeries && this.duration_h == accumulator.duration_h) {
            if (this.signalResolution_h == accumulator.signalResolution_h) {
                for (int i = 0; i < timeSeries.length; i++) {
                    this.timeSeries[i] -= accumulator.timeSeries[i];
                }
                this.maximumPower_kW = Arrays.stream(this.timeSeries).max().getAsDouble();
                this.minimumPower_kW = Arrays.stream(this.timeSeries).min().getAsDouble();
            } else if (this.signalResolution_h > accumulator.signalResolution_h
                    && this.signalResolution_h % accumulator.signalResolution_h == 0) {
                for (int i = 0; i < timeSeries.length; i++) {
                    double averageSubtractedValue_kW = 0;
                    int resolutionRatio = (int) (this.signalResolution_h / accumulator.signalResolution_h);
                    for (int j = 0; j < resolutionRatio; j++) {
                        int accumulatorIndex = i * resolutionRatio + j;
                        averageSubtractedValue_kW += accumulator.timeSeries[accumulatorIndex] / resolutionRatio;
                    }
                    this.timeSeries[i] -= averageSubtractedValue_kW;
                }
                this.maximumPower_kW = Arrays.stream(this.timeSeries).max().getAsDouble();
                this.minimumPower_kW = Arrays.stream(this.timeSeries).min().getAsDouble();
            } else {
                throw new RuntimeException(
                        "Cannot subtract accumulator: resolutions must be equal or an integer multiple of each "
                        + "other where the added accumulator resolution (timestep_h) cannot be larger than the "
                        + "target."
                );
            }
        } else if ((!this.hasTimeSeries && !accumulator.hasTimeSeries)
                && (this.duration_h == accumulator.duration_h)
                && (this.signalResolution_h == accumulator.signalResolution_h)) {
            this.totalEnergy_kWh -= accumulator.totalEnergy_kWh;
            // These values below we can not determine since we have no timeSeries (but you can still call
            // getSumPositive()...)
            this.totalPositiveEnergy_kWh = 0;
            this.totalNegativeEnergy_kWh = 0;
            this.maximumPower_kW = 0;
            this.minimumPower_kW = 0;
        } else {
            throw new RuntimeException("Impossible to subtract these incompatible accumulators");
        }
        return this;
    }

    public DataSet getDataSet(double startTime_h) {
        if (this.hasTimeSeries) {
            DataSet dataSet = new DataSet(timeSeries.length);
            for (int i = 0; i < timeSeries.length; i++) {
                dataSet.add(startTime_h + i * this.signalResolution_h, roundToDecimal(this.timeSeries[i], 3));
            }
            return dataSet;
        } else {
            throw new RuntimeException("Impossible to create DataSet from accumulator without timeSeries.");
        }
    }

    public DataSet getDataSet(double startTime_h, double dataSetSignalResolution_h) {
        if (this.hasTimeSeries) {
            if (dataSetSignalResolution_h % this.signalResolution_h == 0) {
                int accumulatorEntries = roundToInt(
                        // number of entries in accumulator per dataset entry
                dataSetSignalResolution_h / this.signalResolution_h);
                if (duration_h % dataSetSignalResolution_h == 0) {
                    int dataSetSize = roundToInt(duration_h / dataSetSignalResolution_h);
                    DataSet dataSet = new DataSet(dataSetSize);
                    for (int i = 0; i < dataSetSize; i++) {
                        double value = 0;
                        for (int j = 0; j < accumulatorEntries; j++) {
                            value += this.timeSeries[accumulatorEntries * i + j];
                        }
                        value /= accumulatorEntries;
                        dataSet.add(startTime_h + i * dataSetSignalResolution_h, roundToDecimal(value, 3));
                    }
                    return dataSet;
                } else {
                    throw new RuntimeException(
                            "Impossible to create DataSet from accumulator: signal resolution does not divide into timeseries"
                    );
                }
            } else {
                throw new RuntimeException(
                        "Impossible to create DataSet from accumulator with signal resolution that is not a "
                        + "multiple of the accumulator's signal resolution."
                );
            }
        } else {
            throw new RuntimeException("Impossible to create DataSet from accumulator without timeSeries.");
        }
    }

    public DataSet getDataSet(double startTime_h, double accumulatorStartTime_h, double accumulatorEndTime_h) {
        double dataSetDuration_h = accumulatorEndTime_h - accumulatorStartTime_h;
        if (dataSetDuration_h > duration_h) {
            throw new RuntimeException("Too long dataSet interval requested from Accumulator.getDataSet().");
        }
        int startIndex = roundToInt(accumulatorStartTime_h / signalResolution_h);
        int endIndex = roundToInt(accumulatorEndTime_h / signalResolution_h);
        startIndex = max(0, startIndex);
        // endIndex = max(endIndex, roundToInt(dataSetDuration_h/signalResolution_h));
        endIndex = min(endIndex, arraySize);
        // startIndex = min(startIndex, endIndex - roundToInt(dataSetDuration_h/signalResolution_h));
        if (this.hasTimeSeries) {
            DataSet dataSet = new DataSet(endIndex - startIndex);
            for (int i = startIndex; i < endIndex; i++) {
                dataSet.add(startTime_h + i * this.signalResolution_h, roundToDecimal(this.timeSeries[i], 3));
            }
            return dataSet;
        } else {
            throw new RuntimeException("Impossible to create DataSet from accumulator without timeSeries.");
        }
    }

    @Override
    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();

        stringBuilder.append("Total Energy [kWh]: ");
        stringBuilder.append(this.totalEnergy_kWh);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Duration [h]: ");
        stringBuilder.append(this.duration_h);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Signal Resolution [h]:");
        stringBuilder.append(this.signalResolution_h);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Has Timeseries: ");
        stringBuilder.append(this.hasTimeSeries);

        return stringBuilder.toString();
    }

    /* What does this do?
  public double[] getTimeSeriesIntegral_kWh() {
      if (!hasTimeSeries) { // Fill timeseries with constant value
          double[] temporaryTimeSeries = new double[arraySize];
          double averageValue = this.totalEnergy_kWh / arraySize;
          Arrays.fill(temporaryTimeSeries, averageValue);
          return temporaryTimeSeries;
      } else {
          return ArrayMath.arrayMultiply(timeSeries.clone(), this.signalResolution_h);
      }
  } */
    public Double getY(int i) {
        if (!hasTimeSeries) {
            return null;
        } else {
            return timeSeries[i];
        }
    }
}
