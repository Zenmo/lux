package energy.lux.engine.holonalgorithms;

import java.util.Random;

/**
 * A seeded day of 96 quarter hours, shaped like the days the ISIE aggregator schedules: a day-ahead price with
 * a midday dip and an evening peak, the load of the rest of the neighbourhood with a PV dip that can turn into
 * feed-in, and a congestion deadzone close to the largest load, so that congestion is active on some days and
 * not on others.
 * <p>
 * StrictMath rather than Math, because Math.sin may differ in the last bit between JVMs, and the recorded
 * schedules would then depend on the machine that recorded them. Random is specified to give the same
 * sequence everywhere, nextGaussian included.
 */
record SyntheticDay(double[] priceCurve_eurpMWh, double[] load_kW, double congestionDeadzone_kW) {
    static final int timeStepsInDay = 96;
    static final double timeStep_h = 0.25;

    static SyntheticDay generate(Random random) {
        double[] priceCurve_eurpMWh = generatePriceCurve(random);
        double[] load_kW = generateLoad(random);
        double congestionDeadzone_kW = largestAbsoluteValue(load_kW) * (0.85 + 0.3 * random.nextDouble());
        return new SyntheticDay(priceCurve_eurpMWh, load_kW, congestionDeadzone_kW);
    }

    /**
     * The net load of one house with PV: a few hundred watts at night, an evening peak, and feed-in around noon,
     * so that the house imports in some timesteps and exports in others.
     */
    static double[] generateHouseLoad(Random random) {
        double[] houseLoad_kW = new double[timeStepsInDay];
        double solarProduction_kW = 2 + 3 * random.nextDouble();
        for (int i = 0; i < timeStepsInDay; i++) {
            double hour = i * timeStep_h;
            houseLoad_kW[i] = 0.5
                    + 0.4 * StrictMath.sin(2 * StrictMath.PI * (hour - 12) / 24)
                    - solarProduction_kW * bump(hour, 13, 2.5)
                    + 0.1 * random.nextGaussian();
        }
        return houseLoad_kW;
    }

    private static double[] generatePriceCurve(Random random) {
        double[] priceCurve_eurpMWh = new double[timeStepsInDay];
        double solarDipDepth_eurpMWh = 60 * random.nextDouble();
        for (int i = 0; i < timeStepsInDay; i++) {
            double hour = i * timeStep_h;
            priceCurve_eurpMWh[i] = 70
                    + 30 * StrictMath.sin(2 * StrictMath.PI * (hour - 12) / 24)
                    - solarDipDepth_eurpMWh * bump(hour, 13, 2.5)
                    + 8 * random.nextGaussian();
        }
        return priceCurve_eurpMWh;
    }

    private static double[] generateLoad(Random random) {
        double[] load_kW = new double[timeStepsInDay];
        double baseLoad_kW = 100 + 100 * random.nextDouble();
        double eveningAmplitude_kW = 50 + 100 * random.nextDouble();
        double solarProduction_kW = 300 * random.nextDouble();
        for (int i = 0; i < timeStepsInDay; i++) {
            double hour = i * timeStep_h;
            load_kW[i] = baseLoad_kW
                    + eveningAmplitude_kW * StrictMath.sin(2 * StrictMath.PI * (hour - 12) / 24)
                    - solarProduction_kW * bump(hour, 13, 3)
                    + 15 * random.nextGaussian();
        }
        return load_kW;
    }

    private static double bump(double hour, double centre_h, double width_h) {
        double distance = (hour - centre_h) / width_h;
        return StrictMath.exp(-distance * distance);
    }

    private static double largestAbsoluteValue(double[] values) {
        double largest = 0;
        for (double value : values) {
            largest = Math.max(largest, Math.abs(value));
        }
        return largest;
    }
}
