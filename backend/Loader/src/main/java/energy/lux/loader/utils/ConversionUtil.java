package energy.lux.loader.utils;

import java.util.List;

import energy.lux.engine.dataclasses.J_TimeParameters;

/**
 * Pure static conversion methods between the type the input data arrives in and the type the engine wants.
 */
public final class ConversionUtil {

    private ConversionUtil() {}

    public static double[] f_timeSeriesToQuarterHourlyDoubleArray(com.zenmo.zummon.companysurvey.TimeSeries timeSeries,
                                                                  J_TimeParameters timeParameters) {
        int targetYear = timeParameters.getStartYear();
        if (timeSeries == null) {
            return null;
        }
        if (!timeSeries.hasNumberOfValuesForOneYear()) {
            System.err.println("Time series has too few values for one year");
            return null;
        }
        return f_convertFloatArrayToDoubleArray(timeSeries.convertToQuarterHourly().getFullYearOrFudgeIt(targetYear));
    }

    public static double[] f_convertFloatArrayToDoubleArray(float[] floatArray) {
        if (floatArray == null) {
            return null;
        }
        double[] doubleArray = new double[floatArray.length];
        for (int i = 0; i < floatArray.length; i++) {
            doubleArray[i] = floatArray[i];
        }
        return doubleArray;
    }

    public static double[] doubleListToArray(List<Double> list) {
        double[] array = new double[list.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = list.get(i);
        }
        return array;
    }
}
