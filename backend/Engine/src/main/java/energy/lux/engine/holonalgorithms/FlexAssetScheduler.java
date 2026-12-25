package energy.lux.engine.holonalgorithms;

import energy.lux.engine.utils.DoubleCompare;
import java.util.Arrays;
import java.util.Comparator;

/**
 * FlexAssetScheduler
 */
public class FlexAssetScheduler {
    /**
     * A timeslot counts as full while it is still this far short of the maximum power, so that much power per slot
     * is never handed out.
     */
    private static final double slotConsideredFullMargin_kW = 0.001;

    /**
     * Schedules the work of a flex asset on top of the load before it, in small blocks of energy at the cheapest
     * allowed moments, until the work is done. The market carries the feedback that belongs to this asset.
     */
    public static double[] scheduleWrapper(
            double[] previousLoadProfile_kW,
            VirtualFlexAsset asset,
            double work_kWh,
            VirtualMarket market,
            double timeStep_h
    ) {
        double[] newLoadProfile_kW = Arrays.copyOf(previousLoadProfile_kW, previousLoadProfile_kW.length);
        if (asset.maximumPower_kW == 0) {
            return newLoadProfile_kW;
        }

        double workRemaining_kWh = work_kWh;

        while (DoubleCompare.greaterThanZero(workRemaining_kWh)) {
            double[] localMarginalPriceCurve_eurpMWh = market.getMarginalPriceCurveUpwards(
                    subtractArrays(newLoadProfile_kW, previousLoadProfile_kW),
                    newLoadProfile_kW
            );

            workRemaining_kWh = scheduleIteration(
                    newLoadProfile_kW,
                    asset,
                    workRemaining_kWh,
                    market,
                    timeStep_h,
                    localMarginalPriceCurve_eurpMWh
            );
        }

        return newLoadProfile_kW;
    }

    // Modifies loadProfile_kW in place.
    private static double scheduleIteration(
            double[] loadProfile_kW,
            VirtualFlexAsset asset,
            double workRemaining_kWh,
            VirtualMarket market,
            double timeStep_h,
            double[] localMarginalPriceCurve_eurpMWh
    ) {
        int[] cheapestTimeIndexesSorted = argsort(localMarginalPriceCurve_eurpMWh);
        int i = 0;

        while (asset.profile_kW[cheapestTimeIndexesSorted[i]] >= asset.maximumPower_kW - slotConsideredFullMargin_kW
                || !asset.allowedOperatingTimes[cheapestTimeIndexesSorted[i]]) {
            i++;
            // Bound on the number of slots, not on the last index: stopping a slot early made
            // the most expensive usable slot unreachable, losing up to one timestep of charging.
            if (i == cheapestTimeIndexesSorted.length) {
                // Every slot this asset may use is full. Leaving a rounding remainder is normal,
                // because of the margin by which a slot already counts as full. Work beyond that
                // really does not fit and is worth failing over.
                double roundingRemainder_kWh = slotConsideredFullMargin_kW * timeStep_h * loadProfile_kW.length;
                if (workRemaining_kWh > roundingRemainder_kWh) {
                    throw new RuntimeException(
                            "Warning: No more scheduling opportunities available! Work remaining: " + workRemaining_kWh
                    );
                }
                return 0;
            }
        }

        double addedPower_kW = Math.min(asset.minimumPower_kW, workRemaining_kWh / timeStep_h);

        loadProfile_kW[cheapestTimeIndexesSorted[i]] += addedPower_kW;
        asset.profile_kW[cheapestTimeIndexesSorted[i]] += addedPower_kW;
        workRemaining_kWh -= addedPower_kW * timeStep_h;

        return workRemaining_kWh;
    }

    private static int[] argsort(final double[] a) {
        return argsort(a, true);
    }

    private static int[] argsort(final double[] a, final boolean ascending) {
        Integer[] indexes = new Integer[a.length];
        for (int i = 0; i < indexes.length; i++) {
            indexes[i] = i;
        }
        Arrays.sort(indexes, new Comparator<Integer>() {
            @Override
            public int compare(final Integer i1, final Integer i2) {
                return (ascending ? 1 : -1) * Double.compare(a[i1], a[i2]);
            }
        });
        return asArray(indexes);
    }

    private static <T extends Number> int[] asArray(final T... a) {
        int[] b = new int[a.length];
        for (int i = 0; i < b.length; i++) {
            b[i] = a[i].intValue();
        }
        return b;
    }

    private static double[] subtractArrays(double[] a, double[] b) {
        double[] result = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            result[i] = a[i] - b[i];
        }
        return result;
    }
}
