package energy.lux.engine.datastructures;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.utils.LUXMath;
import java.io.*;

/**
 * TimeSeries
 */
@JsonIgnoreType
public class TimeSeries implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private double[] timeSeries;
    private double duration_h;
    private double signalResolution_h = 0.25;
    private double timeStep_h = 0.25;
    private double sampleWeight = timeStep_h / signalResolution_h;
    private double maximum = 0;
    private double minimum = 0;
    private int numberOfStepsAdded = 0;
    private int numberOfStepsAddedThisEntry = 0;

    // Used when signal resolution is different from the timestep
    /**
     * Default constructor
     */
    public TimeSeries() {
    }

    /**
     * Constructor initializing the fields
     */
    public TimeSeries(double signalResolution_h, double duration_h) {
        if (signalResolution_h < this.timeStep_h) {
            throw new RuntimeException(
                    "Impossible to construct an Accumulator with Signal Resolution: "
                    + signalResolution_h
                    + " h, as it is shorter than the timestep."
            );
        }

        this.signalResolution_h = signalResolution_h;
        this.sampleWeight = timeStep_h / signalResolution_h;
        this.duration_h = duration_h;
        // this.arraySize = (int) Math.round(duration_h / signalResolution_h);
        timeSeries = new double[(int) Math.round(duration_h / signalResolution_h)];
    }

    public void setTimeStep_h(double timeStep_h) {
        this.timeStep_h = timeStep_h;
        sampleWeight = timeStep_h / signalResolution_h;
    }

    public void reset() {
        numberOfStepsAdded = 0;
        maximum = 0;
        minimum = 0;
        timeSeries = new double[(int) Math.round(duration_h / signalResolution_h)];
    }

    public TimeSeries getClone() {
        TimeSeries clonedTimeSeries = new TimeSeries(this.signalResolution_h, this.duration_h);
        clonedTimeSeries.timeStep_h = this.timeStep_h;
        clonedTimeSeries.timeSeries = this.timeSeries.clone();
        clonedTimeSeries.maximum = this.maximum;
        clonedTimeSeries.minimum = this.minimum;
        clonedTimeSeries.numberOfStepsAdded = this.numberOfStepsAdded;
        clonedTimeSeries.numberOfStepsAddedThisEntry = this.numberOfStepsAddedThisEntry;
        return clonedTimeSeries;
    }

    public void addStep(double value) {
        this.timeSeries[this.numberOfStepsAdded] += value * sampleWeight;

        if (value > maximum) {
            maximum = value;
        }
        if (value < minimum) {
            minimum = value;
        }

        this.numberOfStepsAddedThisEntry++;
        if (this.numberOfStepsAddedThisEntry == roundToInt(this.signalResolution_h / this.timeStep_h)) {
            this.numberOfStepsAddedThisEntry = 0;
            this.numberOfStepsAdded++;
        }
    }

    public double getSum() {
        return LUXMath.sumArray(timeSeries);
        // return sum;
    }

    public double getSumPositive() {
        return LUXMath.sumArrayPositive(timeSeries);
        // return positiveSum;
    }

    public double getSumNegative() {
        return LUXMath.sumArrayNegative(timeSeries);
        // return negativeSum;
    }

    public double[] getTimeSeries() {
        return this.timeSeries;
    }

    public void setTimeSeries(double[] timeSeries) {
        this.timeSeries = timeSeries;
    }

    public Double getY(int i) {
        return timeSeries[i];
    }

    public double getMaximum() {
        return maximum;
    }

    public double getMinimum() {
        return minimum;
    }

    public double getSignalResolution_h() {
        return this.signalResolution_h;
    }

    public double getDuration() {
        return duration_h;
    }

    public TimeSeries add(TimeSeries otherTimeSeries) {
        if ((this.duration_h == otherTimeSeries.duration_h) && (this.signalResolution_h == otherTimeSeries.signalResolution_h)) {
            for (int i = 0; i < this.timeSeries.length; i++) {
                this.timeSeries[i] += otherTimeSeries.timeSeries[i];
            }
        } else {
            throw new RuntimeException("Impossible to add these incompatible timeSeries");
        }
        return this;
    }

    public TimeSeries subtract(TimeSeries otherTimeSeries) {
        if ((this.duration_h == otherTimeSeries.duration_h) && (this.signalResolution_h == otherTimeSeries.signalResolution_h)) {
            for (int i = 0; i < this.timeSeries.length; i++) {
                this.timeSeries[i] -= otherTimeSeries.timeSeries[i];
            }
        } else {
            throw new RuntimeException("Impossible to subtract these incompatible timeSeries");
        }
        return this;
    }

    public DataSet getDataSet(double startTime_h) {
        DataSet dataSet = new DataSet(timeSeries.length);
        for (int i = 0; i < timeSeries.length; i++) {
            dataSet.add(startTime_h + i * this.signalResolution_h, this.timeSeries[i]);
        }

        return dataSet;
    }

    public DataSet getDataSet(double startTime_h, double accumulatorStartTime_h, double accumulatorEndTime_h) {
        double dataSetDuration_h = accumulatorEndTime_h - accumulatorStartTime_h;
        if (dataSetDuration_h > duration_h) {
            throw new RuntimeException("Too long dataSet interval requested from Accumulator.getDataSet().");
        }
        int startIndex = roundToInt(accumulatorStartTime_h / this.signalResolution_h);
        int endIndex = roundToInt(accumulatorEndTime_h / this.signalResolution_h);
        startIndex = max(0, startIndex);
        // endIndex = max(endIndex, roundToInt(dataSetDuration_h/signalResolution_h));
        endIndex = min(endIndex, roundToInt(duration_h / signalResolution_h));
        // startIndex = min(startIndex, endIndex - roundToInt(dataSetDuration_h/signalResolution_h));
        DataSet dataSet = new DataSet(endIndex - startIndex);
        for (int i = startIndex; i < endIndex; i++) {
            dataSet.add(startTime_h + i * this.signalResolution_h, roundToDecimal(this.timeSeries[i], 3));
        }
        return dataSet;
    }

    public int getLength() {
        return timeSeries.length;
    }

    @Override
    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();

        stringBuilder.append("TimeSeries, current number of steps in time-series: ");
        stringBuilder.append(this.numberOfStepsAdded);

        return stringBuilder.toString();
    }
}
