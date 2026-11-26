package energy.lux.engine.holonalgorithms;

/**
 * Where the grid connection of the asset being scheduled crosses zero net load. Taking from the grid costs the taxes
 * and the time of use tariff on top of the price, feeding in earns the bare price. A step of the default size, a share
 * of the maximum power, would carry a house that takes 0.3 kW over zero to feed in 0.2 kW at the price of what it saves
 * on taking. So the schedulers shorten a step that would cross zero to end on it, and the next step from there is
 * priced on the other side. A step that cannot be shortened, such as an EV that jumps to its minimum power, is priced
 * by its share on each side by J_VirtualMarket instead.
 *
 * @param market          the market the asset is scheduled on, which holds the net load of its grid connection
 * @param startProfile_kW the profile the asset had before this schedule, such as the charging obligation of a V2G EV.
 *                        The grid connection load of the market includes it already, so only what the schedule adds on
 *                        top counts.
 */
public record J_ZeroNetLoad(J_VirtualMarket market, double[] startProfile_kW) {
    // For a schedule that is not tied to a grid connection.
    public static J_ZeroNetLoad none() {
        return new J_ZeroNetLoad(null, null);
    }

    /**
     * How far the asset may move up in this timestep before its grid connection starts to take from the grid.
     *
     * @param profile_kW the profile of the asset as scheduled so far, comparable to startProfile_kW
     */
    public double roomUp_kW(double[] profile_kW, int timeStep) {
        if (this.market == null) {
            return Double.POSITIVE_INFINITY;
        }
        return this.market.getRoomUpToZeroNetLoad_kW(timeStep, addedByThisSchedule_kW(profile_kW, timeStep));
    }

    // The mirror image of roomUp_kW, before the grid connection starts to feed in.
    public double roomDown_kW(double[] profile_kW, int timeStep) {
        if (this.market == null) {
            return Double.POSITIVE_INFINITY;
        }
        return this.market.getRoomDownToZeroNetLoad_kW(timeStep, addedByThisSchedule_kW(profile_kW, timeStep));
    }

    private double addedByThisSchedule_kW(double[] profile_kW, int timeStep) {
        return profile_kW[timeStep] - this.startProfile_kW[timeStep];
    }
}
