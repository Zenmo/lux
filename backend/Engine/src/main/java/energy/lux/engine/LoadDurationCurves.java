package energy.lux.engine;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;

import static com.anylogic.engine.Utilities.roundToInt;
import com.anylogic.engine.analysis.DataSet;

import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.utils.LUXMath;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * LoadDurationCurves
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class LoadDurationCurves implements Serializable {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private boolean firstRun = true;
    public int arraySize;
    private double[] netLoadArrayAnnual_kW;
    public double[] loadDurationCurveTotalArray_kW;
    private double[] netLoadArraySummerweek_kW;
    private double[] netLoadArrayWinterweek_kW;
    private double[] netLoadArrayDaytime_kW;
    private double[] netLoadArrayNighttime_kW;
    private double[] netLoadArrayWeekday_kW;
    private double[] netLoadArrayWeekend_kW;
    public DataSet loadDurationCurveTotal_kW;
    // area.dataNetbelastingDuurkrommeYearVorige_kW = new
    // DataSet(roundToInt(365*24/energyModel.timeStep_h));
    public DataSet loadDurationCurveSummer_kW;
    // = new DataSet(roundToInt(7*24/energyModel.timeStep_h));
    public DataSet loadDurationCurveWinter_kW;
    // = new DataSet(roundToInt(7*24/energyModel.timeStep_h));
    public DataSet loadDurationCurveDaytime_kW;
    // = new
    // DataSet(roundToInt((energyModel.runEndTime_h-energyModel.runStartTime_h)/2/energyModel.timeStep_h));
    public DataSet loadDurationCurveNighttime_kW;
    // = new
    // DataSet(roundToInt((energyModel.runEndTime_h-energyModel.runStartTime_h)/2/energyModel.timeStep_h));
    public DataSet loadDurationCurveWeekday_kW;
    // = new DataSet(roundToInt(arraySize/7.0*5)+100);
    public DataSet loadDurationCurveWeekend_kW;
    // = new DataSet(roundToInt(arraySize/7.0*2)+100);
    public DataSet previousLoadDurationCurveTotal_kW;

    /**
     * Default constructor
     */
    public LoadDurationCurves() {
    }

    public LoadDurationCurves(double[] loadArray_kW, TimeParameters timeParameters) {
        calculateLoadDurationCurves(loadArray_kW, timeParameters);
    }

    public void calculateLoadDurationCurves(double[] loadArray_kW, TimeParameters timeParameters) {
        // This is quite a large function so for readability we define
        double timeStep_h = timeParameters.getTimeStep_h();

        this.arraySize = loadArray_kW.length;
        if (loadDurationCurveTotal_kW != null) {
            if (previousLoadDurationCurveTotal_kW != null) {
                // Not second run either!
                previousLoadDurationCurveTotal_kW.reset();
            } else {
                previousLoadDurationCurveTotal_kW = new DataSet(arraySize);
            }
            firstRun = false;
        }

        this.netLoadArrayAnnual_kW = Arrays.copyOf(loadArray_kW, arraySize);
        this.loadDurationCurveTotalArray_kW = new double[arraySize];
        this.netLoadArraySummerweek_kW = new double[roundToInt(168 / timeStep_h)];
        this.netLoadArrayWinterweek_kW = new double[roundToInt(168 / timeStep_h)];
        this.netLoadArrayDaytime_kW = new double[arraySize / 2];
        this.netLoadArrayNighttime_kW = new double[arraySize / 2];
        // For different years the amount of weekdays and weekend days may be different, so the size
        // will be variable for now
        ArrayList<Double> listNetLoadArrayWeekday_kW = new ArrayList<>();
        ArrayList<Double> listNetLoadArrayWeekend_kW = new ArrayList<>();

        int winterIndex = 0;
        int summerIndex = 0;
        int dayIndex = 0;
        int nightIndex = 0;
        int weekdayIndex = 0;
        int weekendIndex = 0;
        // index with peak import
        int maximumIndex = LUXMath.indexOfMaximum(loadArray_kW);
        // index with peak export
        int minimumIndex = LUXMath.indexOfMinimum(loadArray_kW);
        // The peak weeks stay inside the year, so they always hold a whole week.
        int weekSteps = roundToInt(168 / timeStep_h);
        int summerWeekStart = roundToInt(
                RapidRunData.getPeakWindowStart_h(minimumIndex * timeStep_h, 168, arraySize * timeStep_h) / timeStep_h
        );
        int winterWeekStart = roundToInt(
                RapidRunData.getPeakWindowStart_h(maximumIndex * timeStep_h, 168, arraySize * timeStep_h) / timeStep_h
        );
        // double[] annualElectricityBalanceTimeSeries_kW =
        // annualElectricityBalanceAccumulator_kW.getTimeSeries();
        boolean replaceSummerWinterWithPeaks = true;

        for (int i = 0; i < arraySize; i++) {
            if (!firstRun) {
                // First we make sure to store our previous Load Curve
                previousLoadDurationCurveTotal_kW.add(i * timeStep_h, loadDurationCurveTotal_kW.getY(i));
            }

            if (replaceSummerWinterWithPeaks) {
                // peak weeks
                if (i >= summerWeekStart && i < summerWeekStart + weekSteps) {
                    netLoadArraySummerweek_kW[summerIndex] = -netLoadArrayAnnual_kW[i];
                    summerIndex++;
                }

                if (i >= winterWeekStart && i < winterWeekStart + weekSteps) {
                    netLoadArrayWinterweek_kW[winterIndex] = -netLoadArrayAnnual_kW[i];
                    winterIndex++;
                }
            } else {
                // summer/winter
                if (timeParameters.getRunStartTime_h() + i * timeStep_h > timeParameters.getStartOfSummerWeek_h()
                        && timeParameters.getRunStartTime_h() + i * timeStep_h <= timeParameters.getStartOfSummerWeek_h()
                        + 24 * 7) {
                    netLoadArraySummerweek_kW[summerIndex] = -netLoadArrayAnnual_kW[i];
                    summerIndex++;
                }
                if (timeParameters.getRunStartTime_h() + i * timeStep_h > timeParameters.getStartOfWinterWeek_h()
                        && timeParameters.getRunStartTime_h() + i * timeStep_h <= timeParameters.getStartOfWinterWeek_h()
                        + 24 * 7) {
                    netLoadArrayWinterweek_kW[winterIndex] = -netLoadArrayAnnual_kW[i];
                    winterIndex++;
                }
            }
            // day/night
            if (i * timeStep_h % 24 > 6 && i * timeStep_h % 24 <= 18) {
                // daytime
                netLoadArrayDaytime_kW[dayIndex] = -netLoadArrayAnnual_kW[i];
                dayIndex++;
            } else {
                netLoadArrayNighttime_kW[nightIndex] = -netLoadArrayAnnual_kW[i];
                nightIndex++;
            }
            // Weekday/weekend
            if (((timeParameters.getRunStartTime_h() + i * timeStep_h + timeParameters.getHoursSinceMondayAt1January_h()) % (24 * 7)) < (24 * 5)) {
                // Simulation starts on a Thursday, hence the +3 day offset on time_h
                listNetLoadArrayWeekday_kW.add(-netLoadArrayAnnual_kW[i]);
                weekdayIndex++;
            } else {
                listNetLoadArrayWeekend_kW.add(-netLoadArrayAnnual_kW[i]);
                weekendIndex++;
            }
        }
        // Now we have the size of the weekday & weekend arrays.
        this.netLoadArrayWeekday_kW = new double[listNetLoadArrayWeekday_kW.size()];
        this.netLoadArrayWeekend_kW = new double[listNetLoadArrayWeekend_kW.size()];
        for (int i = 0; i < listNetLoadArrayWeekday_kW.size(); i++) {
            this.netLoadArrayWeekday_kW[i] = listNetLoadArrayWeekday_kW.get(i);
        }
        for (int i = 0; i < listNetLoadArrayWeekend_kW.size(); i++) {
            this.netLoadArrayWeekend_kW[i] = listNetLoadArrayWeekend_kW.get(i);
        }
        // Sort all arrays
        Arrays.sort(netLoadArrayAnnual_kW);

        Arrays.sort(netLoadArraySummerweek_kW);
        Arrays.sort(netLoadArrayWinterweek_kW);
        Arrays.sort(netLoadArrayDaytime_kW);
        Arrays.sort(netLoadArrayNighttime_kW);
        Arrays.sort(netLoadArrayWeekday_kW);
        Arrays.sort(netLoadArrayWeekend_kW);
        // int arraySize;
        // Year
        //   	arraySize = netLoadArrayAnnual_kW.length;
        // ArrayUtils.reverse(netLoadArrayAnnual_kW);
        loadDurationCurveTotal_kW = new DataSet(roundToInt(arraySize));
        for (int i = 0; i < arraySize; i++) {
            loadDurationCurveTotalArray_kW[i] = netLoadArrayAnnual_kW[arraySize - i - 1];
            loadDurationCurveTotal_kW.add(i * timeStep_h, loadDurationCurveTotalArray_kW[i]);
        }
        // Week
        arraySize = netLoadArraySummerweek_kW.length;
        loadDurationCurveSummer_kW = new DataSet(arraySize);
        loadDurationCurveWinter_kW = new DataSet(arraySize);
        for (int i = 0; i < arraySize; i++) {
            loadDurationCurveSummer_kW.add(i * timeStep_h, -netLoadArraySummerweek_kW[i]);
            loadDurationCurveWinter_kW.add(i * timeStep_h, -netLoadArrayWinterweek_kW[i]);
        }
        // Day / Night
        arraySize = netLoadArrayDaytime_kW.length;
        loadDurationCurveDaytime_kW = new DataSet(arraySize);
        loadDurationCurveNighttime_kW = new DataSet(arraySize);
        for (int i = 0; i < arraySize; i++) {
            loadDurationCurveDaytime_kW.add(i * timeStep_h, -netLoadArrayDaytime_kW[i]);
            loadDurationCurveNighttime_kW.add(i * timeStep_h, -netLoadArrayNighttime_kW[i]);
        }
        // Weekday
        arraySize = netLoadArrayWeekday_kW.length;
        loadDurationCurveWeekday_kW = new DataSet(arraySize);
        for (int i = 0; i < arraySize; i++) {
            loadDurationCurveWeekday_kW.add(i * timeStep_h, -netLoadArrayWeekday_kW[i]);
        }
        // Weekend
        arraySize = netLoadArrayWeekend_kW.length;
        loadDurationCurveWeekend_kW = new DataSet(arraySize);
        for (int i = 0; i < arraySize; i++) {
            loadDurationCurveWeekend_kW.add(i * timeStep_h, -netLoadArrayWeekend_kW[i]);
        }
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
