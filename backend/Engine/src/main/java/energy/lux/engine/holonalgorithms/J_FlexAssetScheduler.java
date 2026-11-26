package energy.lux.engine.holonalgorithms;

import energy.lux.engine.utils.DoubleCompare;
import java.util.Arrays;
import java.util.Comparator;

/**
 * J_FlexAssetScheduler
 */
public class J_FlexAssetScheduler {
    /**
     * A timeslot counts as full while it is still this far short of the maximum power, so that much power per slot
     * is never handed out.
     */
    private static final double slotConsideredFullMargin_kW = 0.001;
    private static final int noTimeStep = -1;

    /**
     * Schedules the work of a flex asset on top of the load before it, in small blocks of energy at the cheapest
     * allowed moments, until the work is done. The market carries the feedback that belongs to this asset.
     */
    public static double[] scheduleWrapper(
            double[] previousLoadProfile_kW,
            J_VirtualFlexAsset asset,
            double work_kWh,
            J_VirtualMarket market,
            double timeStep_h
    ) {
        double[] newLoadProfile_kW = Arrays.copyOf(previousLoadProfile_kW, previousLoadProfile_kW.length);
        if (asset.maxPower_kW == 0) {
            return newLoadProfile_kW;
        }

        double workRemaining_kWh = work_kWh;
        J_ZeroNetLoad zeroNetLoad = new J_ZeroNetLoad(market, asset.profile_kW.clone());

        while (DoubleCompare.greaterThanZero(workRemaining_kWh)) {
            double[] localMarginalPriceCurve_eurpMWh = market.getMarginalPriceCurveUpwards(
                    subtractArrays(newLoadProfile_kW, previousLoadProfile_kW),
                    newLoadProfile_kW,
                    nextSteps_kW(asset, zeroNetLoad)
            );

            workRemaining_kWh = scheduleIteration(
                    newLoadProfile_kW,
                    asset,
                    workRemaining_kWh,
                    market,
                    timeStep_h,
                    localMarginalPriceCurve_eurpMWh,
                    zeroNetLoad
            );
        }

        return newLoadProfile_kW;
    }

    // Modifies loadProfile_kW in place.
    private static double scheduleIteration(
            double[] loadProfile_kW,
            J_VirtualFlexAsset asset,
            double workRemaining_kWh,
            J_VirtualMarket market,
            double timeStep_h,
            double[] localMarginalPriceCurve_eurpMWh,
            J_ZeroNetLoad zeroNetLoad
    ) {
        int[] cheapestTimeIdxsSorted = argsort(localMarginalPriceCurve_eurpMWh);
        int timeStep = findCheapestTimeStepForWork(
                asset,
                cheapestTimeIdxsSorted,
                workRemaining_kWh,
                timeStep_h,
                zeroNetLoad
        );
        double addedPower_kW;
        if (timeStep != noTimeStep) {
            addedPower_kW = calculateAddedPower_kW(asset, timeStep, workRemaining_kWh, timeStep_h, zeroNetLoad);
        } else {
            // Leaving a rounding remainder is normal, because of the margin by which a slot already
            // counts as full.
            double roundingRemainder_kWh = slotConsideredFullMargin_kW * timeStep_h * loadProfile_kW.length;
            if (workRemaining_kWh <= roundingRemainder_kWh) {
                return 0;
            }
            timeStep = findCheapestEmptyTimeStep(asset, cheapestTimeIdxsSorted);
            // Work beyond that really does not fit and is worth failing over.
            if (timeStep == noTimeStep) {
                throw new RuntimeException(
                        "Warning: No more scheduling opportunities available! Work remaining: " + workRemaining_kWh
                );
            }
            addedPower_kW = asset.powerRange.minimumChargePower_kW();
        }

        loadProfile_kW[timeStep] += addedPower_kW;
        asset.profile_kW[timeStep] += addedPower_kW;
        workRemaining_kWh -= addedPower_kW * timeStep_h;

        return workRemaining_kWh;
    }

    /**
     * The cheapest timestep that can take the next move. A move that the remaining work would cut to below the
     * minimum power does not fit, so the last bit of work goes to a timestep that is running already.
     */
    private static int findCheapestTimeStepForWork(
            J_VirtualFlexAsset asset,
            int[] cheapestTimeIdxsSorted,
            double workRemaining_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        for (int timeStep : cheapestTimeIdxsSorted) {
            if (isUsable(asset, timeStep)
                    && landsOnAllowedPower(asset, timeStep, workRemaining_kWh, timeStep_h, zeroNetLoad)) {
                return timeStep;
            }
        }
        return noTimeStep;
    }

    private static boolean isUsable(J_VirtualFlexAsset asset, int timeStep) {
        return asset.profile_kW[timeStep] < asset.maxPower_kW - slotConsideredFullMargin_kW
                && asset.allowedOperatingTimes[timeStep];
    }

    private static boolean landsOnAllowedPower(
            J_VirtualFlexAsset asset,
            int timeStep,
            double workRemaining_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double addedPower_kW = calculateAddedPower_kW(asset, timeStep, workRemaining_kWh, timeStep_h, zeroNetLoad);
        return asset.powerRange.allows(asset.profile_kW[timeStep] + addedPower_kW);
    }

    private static double calculateAddedPower_kW(
            J_VirtualFlexAsset asset,
            int timeStep,
            double workRemaining_kWh,
            double timeStep_h,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double addedPower_kW = Math.min(limitToMaximumPower_kW(asset, timeStep), workRemaining_kWh / timeStep_h);
        return stopAtZeroNetLoad_kW(asset, timeStep, addedPower_kW, zeroNetLoad);
    }

    /**
     * See J_ZeroNetLoad. An EV that charges at its minimum power cannot stop on zero when the house feeds in less than
     * that minimum; its move is then left whole, and the market prices it by its share on each side.
     */
    private static double stopAtZeroNetLoad_kW(
            J_VirtualFlexAsset asset,
            int timeStep,
            double addedPower_kW,
            J_ZeroNetLoad zeroNetLoad
    ) {
        double shortenedPower_kW = Math.min(addedPower_kW, zeroNetLoad.roomUp_kW(asset.profile_kW, timeStep));
        if (!asset.powerRange.allows(asset.profile_kW[timeStep] + shortenedPower_kW)) {
            return addedPower_kW;
        }
        return shortenedPower_kW;
    }

    /**
     * Without a minimum power every slot holds a whole number of steps, so a move ends on the maximum and no limit
     * is needed; applying one anyway would change schedules by rounding. A minimum power takes the slots off that
     * grid, and then the last move has to be shortened.
     */
    private static double limitToMaximumPower_kW(J_VirtualFlexAsset asset, int timeStep) {
        double move_kW = asset.powerRange.moveUp_kW(asset.profile_kW[timeStep]);
        double roomUnderMaximum_kW = asset.maxPower_kW - asset.profile_kW[timeStep];
        return roomUnderMaximum_kW < move_kW - slotConsideredFullMargin_kW ? roomUnderMaximum_kW : move_kW;
    }

    /**
     * The size of the next move in each timestep, for the market to price a move that crosses zero net load by its
     * share on each side. It is the move after stopping on zero, so only a move that cannot stop there crosses it. The
     * remaining work is left out: it only makes the last move smaller.
     */
    private static double[] nextSteps_kW(J_VirtualFlexAsset asset, J_ZeroNetLoad zeroNetLoad) {
        double[] step_kW = new double[asset.profile_kW.length];
        for (int i = 0; i < step_kW.length; i++) {
            step_kW[i] = Math.max(0.0, stopAtZeroNetLoad_kW(asset, i, limitToMaximumPower_kW(asset, i), zeroNetLoad));
        }
        return step_kW;
    }

    /**
     * Where the last bit of work goes when no running timestep can take it. It opens at the minimum power, so the
     * asset does a bit more than the work asked. A work that is a lower bound, as the requirement of an EV is, stays
     * met, and the battery of an EV caps the power itself when it is almost full.
     */
    private static int findCheapestEmptyTimeStep(J_VirtualFlexAsset asset, int[] cheapestTimeIdxsSorted) {
        for (int timeStep : cheapestTimeIdxsSorted) {
            if (isUsable(asset, timeStep) && asset.profile_kW[timeStep] == 0) {
                return timeStep;
            }
        }
        return noTimeStep;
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
