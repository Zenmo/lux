package energy.lux.engine.holonalgorithms;

/**
 * The powers an asset can be set to, and how far a greedy scheduler moves it from the power it has now. Chargers
 * cannot run below a minimum current, so an EV is off or at least at its minimum, in either direction. The minimums
 * differ per direction: an EV typically charges on one phase and discharges on three, both at 6 A.
 * A schedule holds one power per timestep, so the minimums apply to the average of a timestep.
 * With both minimums at 0 every power is allowed and every move is exactly the power step.
 * Power is positive for charging and negative for discharging. The maximums are left to the virtual assets, which
 * already know them.
 *
 * @param powerStep_kW the size of a move between two allowed powers
 */
public record J_PowerRange(double powerStep_kW, double minimumChargePower_kW, double minimumDischargePower_kW) {
    // Powers are summed from moves, so a power meant to be on a minimum or at 0 can be off by rounding.
    private static final double powerMargin_kW = 1e-9;

    public boolean hasMinimumPower() {
        return this.minimumChargePower_kW > 0 || this.minimumDischargePower_kW > 0;
    }

    public boolean allows(double power_kW) {
        return !isBetweenOffAndMinimumCharge(power_kW) && !isBetweenOffAndMinimumDischarge(power_kW);
    }

    /**
     * How far a timestep at this power moves up. A move that would end in a forbidden band stops at the edge of the
     * band, or crosses it when the power is on that edge already.
     */
    public double moveUp_kW(double power_kW) {
        if (allows(power_kW + this.powerStep_kW)) {
            return this.powerStep_kW;
        }
        if (power_kW < -this.minimumDischargePower_kW - powerMargin_kW) {
            return -this.minimumDischargePower_kW - power_kW;
        }
        if (power_kW < -powerMargin_kW) {
            return -power_kW;
        }
        return this.minimumChargePower_kW - power_kW;
    }

    /**
     * How far a timestep at this power moves down, as a positive number. The mirror image of moveUp_kW.
     */
    public double moveDown_kW(double power_kW) {
        if (allows(power_kW - this.powerStep_kW)) {
            return this.powerStep_kW;
        }
        if (power_kW > this.minimumChargePower_kW + powerMargin_kW) {
            return power_kW - this.minimumChargePower_kW;
        }
        if (power_kW > powerMargin_kW) {
            return power_kW;
        }
        return this.minimumDischargePower_kW + power_kW;
    }

    private boolean isBetweenOffAndMinimumCharge(double power_kW) {
        return power_kW > powerMargin_kW && power_kW < this.minimumChargePower_kW - powerMargin_kW;
    }

    private boolean isBetweenOffAndMinimumDischarge(double power_kW) {
        return power_kW < -powerMargin_kW && power_kW > -this.minimumDischargePower_kW + powerMargin_kW;
    }
}
