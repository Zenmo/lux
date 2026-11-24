package energy.lux.engine.utils;

/**
 * LUXMath
 */
public class LUXMath {
    /**
     * Whether {@code value} is a whole number of {@code unit}s, such as a day counted in time steps.
     *
     * <p>{@code value % unit == 0} answers this only while both are exact in binary, as 24 h and 0.25 h are. A
     * step of one minute is 1/60 h, which no double holds exactly, so the remainder comes out as almost one
     * whole unit and never as zero. Comparing the ratio with its nearest whole number works for both.
     */
    public static boolean isWholeMultiple(double value, double unit) {
        double ratio = value / unit;
        return Math.abs(ratio - Math.rint(ratio)) < 1e-9;
    }

    public static double[] addArrays(double[] array1, double[] array2) {
        double[] result = new double[array1.length];
        for (int i = 0; i < array1.length; i++) {
            result[i] = array1[i] + array2[i];
        }
        return result;
    }

    public static int[] addArrays(int[] array1, int[] array2) {
        int[] result = new int[array1.length];

        for (int i = 0; i < array1.length; i++) {
            result[i] = array1[i] + array2[i];
        }
        return result;
    }

    public static double sumArray(double[] array) {
        double sum = 0;
        for (double n : array) {
            sum += n;
        }
        return sum;
    }

    public static int sumArray(int[] array) {
        int sum = 0;
        for (int n : array) {
            sum += n;
        }
        return sum;
    }

    /**
     * Where the highest value is; the first one when it occurs more than once.
     */
    public static int indexOfMax(double[] array) {
        int best = 0;
        for (int i = 1; i < array.length; i++) {
            if (array[i] > array[best]) {
                best = i;
            }
        }
        return best;
    }

    /**
     * Where the lowest value is; the first one when it occurs more than once.
     */
    public static int indexOfMin(double[] array) {
        int best = 0;
        for (int i = 1; i < array.length; i++) {
            if (array[i] < array[best]) {
                best = i;
            }
        }
        return best;
    }

    public static double sumArrayPos(double[] array) {
        double sum = 0;
        for (double n : array) {
            if (n > 0) {
                sum += n;
            }
        }
        return sum;
    }

    public static double sumArrayNeg(double[] array) {
        double sum = 0;
        for (double n : array) {
            if (n < 0) {
                sum += n;
            }
        }
        return sum;
    }

    public static double[] multiplyArray(double[] array, double value) {
        double[] result = new double[array.length];
        for (int i = 0; i < array.length; i++) {
            result[i] = array[i] * value;
        }
        return result;
    }

    public static double[] multiplyArrays(double[] array1, double[] array2) {
        double[] result = new double[array1.length];
        for (int i = 0; i < array1.length; i++) {
            result[i] = array1[i] * array2[i];
        }
        return result;
    }

    public static double[] reciprocal(double[] array) {
        double[] result = new double[array.length];
        for (int i = 0; i < array.length; i++) {
            result[i] = 1.0 / array[i];
        }
        return result;
    }
}
