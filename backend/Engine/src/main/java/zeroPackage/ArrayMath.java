package zeroPackage;

import java.lang.Math;

public class ArrayMath {
    public static double arraySum(double[] array) {
        double sum = 0;
        for (double value : array) {
            sum += value;
        }
        return sum;
    }

    public static double arraySumPositive(double[] array) {
        double positiveSum = 0;
        for (double value : array) {
            positiveSum += Math.max(0.0, value);
        }
        return positiveSum;
    }

    public static double arraySumNegative(double[] array) {
        double negativeSum = 0;
        for (double value : array) {
            negativeSum += Math.min(0.0, value);
        }
        return negativeSum;
    }

    public static double[] arrayMultiply(double[] array, double multiplier) { // Void because original array is
                                                                              // modified!
        // Test if this works properly!
        for (int i = 0; i < array.length; i++) {
            array[i] = array[i] * multiplier;
        }
        return array;
    }

}
