package energy.lux.engine.holonalgorithms;

/**
 * One chain of heat stores as J_HeatPumpScheduler plans it: everything between the heat pump and one demand profile,
 * planned as a single content. Content 0 is empty: a water buffer at its minimum temperature, the RC heat battery at
 * the setpoint.
 * <p>
 * The space heating chain fills its water buffer before the RC heat battery and empties the RC heat battery first, so
 * the RC part of a content is what lies above the buffer capacity, or below 0 once the house has cooled under its
 * setpoint (the buffer is empty by then). Only that part leaks, at its content / τ, so a colder house also loses less.
 * A chain without an RC heat battery, such as the hot water chain, has its buffer capacity equal to its storage
 * capacity and an infinite time constant.
 * <p>
 * As in J_EAStorageHeat, the loss of a timestep follows from the content at its start. draw_kW[i] and the heat are
 * averages over timestep i; a content per timestep is the content at its end.
 */
public class J_VirtualHeatChain {
    public final int length;
    public final double storageCapacity_kWh;
    public final double bufferCapacity_kWh;
    public final double timeConstant_h;
    public final double initialContent_kWh;
    public final double[] draw_kW;
    // Heat in minus draw may not exceed this: the stores cannot take heat faster than their capacityHeat_kW.
    public double maxNetCharge_kW = Double.POSITIVE_INFINITY;
    public double endOfDayFloor_kWh = 0;
    // A hybrid: its gas burner covers in the same timestep what the plan cannot place, so that is not unmet.
    public boolean backupCoversShortfall = false;
    public double[] backupHeat_kW;
    public double unmetHeat_kWh = 0;
    // Null when the heat pump heats this chain at its own COP. The hot water chain has a COP of its own, as hot water
    // is heated to a higher temperature than the space heating.
    public double[] COP_r = null;

    public J_VirtualHeatChain(
            double storageCapacity_kWh,
            double bufferCapacity_kWh,
            double timeConstant_h,
            double initialContent_kWh,
            double[] draw_kW
    ) {
        if (bufferCapacity_kWh < 0 || bufferCapacity_kWh > storageCapacity_kWh) {
            throw new IllegalArgumentException(String.format(
                    "The buffer capacity of a heat chain must be between 0 and its storage capacity of %s kWh, got %s kWh",
                    storageCapacity_kWh,
                    bufferCapacity_kWh
            ));
        }
        if (!(timeConstant_h > 0)) {
            throw new IllegalArgumentException("The time constant of a heat chain must be above 0, got " + timeConstant_h);
        }
        this.length = draw_kW.length;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.bufferCapacity_kWh = bufferCapacity_kWh;
        this.timeConstant_h = timeConstant_h;
        this.initialContent_kWh = initialContent_kWh;
        this.draw_kW = draw_kW;
        this.backupHeat_kW = new double[this.length];
    }

    /**
     * The content the last timestep should end with: what the heat pump needs in hand to keep up with the next day.
     */
    public void setEndOfDayFloor_kWh(double endOfDayFloor_kWh) {
        if (endOfDayFloor_kWh < 0 || endOfDayFloor_kWh > this.storageCapacity_kWh) {
            throw new IllegalArgumentException(String.format(
                    "The end of day floor of a heat chain must be between 0 and its storage capacity of %s kWh, got %s kWh",
                    this.storageCapacity_kWh,
                    endOfDayFloor_kWh
            ));
        }
        this.endOfDayFloor_kWh = endOfDayFloor_kWh;
    }

    public void setCOP_r(double[] COP_r) {
        if (COP_r.length != this.length) {
            throw new IllegalArgumentException(String.format(
                    "The COP of a heat chain has %d timesteps, the chain %d",
                    COP_r.length,
                    this.length
            ));
        }
        this.COP_r = COP_r;
    }

    public void setMaxNetCharge_kW(double maxNetCharge_kW) {
        this.maxNetCharge_kW = maxNetCharge_kW;
    }

    public void setBackupCoversShortfall(boolean backupCoversShortfall) {
        this.backupCoversShortfall = backupCoversShortfall;
    }

    public double getHeatBatteryContent_kWh(double content_kWh) {
        return Math.max(0, content_kWh - this.bufferCapacity_kWh) + Math.min(0, content_kWh);
    }

    public double getLoss_kW(double content_kWh) {
        return this.getHeatBatteryContent_kWh(content_kWh) / this.timeConstant_h;
    }

    /**
     * The content at the end of every timestep with this heat going in, the backup heat included.
     */
    public double[] getContent_kWh(double[] heat_kW, double timeStep_h) {
        double[] content_kWh = new double[this.length];
        double previousContent_kWh = this.initialContent_kWh;
        for (int i = 0; i < this.length; i++) {
            content_kWh[i] = this.getContentAfter_kWh(previousContent_kWh, heat_kW[i] + this.backupHeat_kW[i], i, timeStep_h);
            previousContent_kWh = content_kWh[i];
        }
        return content_kWh;
    }

    public double getContentAfter_kWh(double previousContent_kWh, double heat_kW, int timeStep, double timeStep_h) {
        double netHeat_kW = heat_kW - this.draw_kW[timeStep] - this.getLoss_kW(previousContent_kWh);
        return previousContent_kWh + netHeat_kW * timeStep_h;
    }

    public double getContentBefore_kWh(double[] content_kWh, int timeStep) {
        return timeStep == 0 ? this.initialContent_kWh : content_kWh[timeStep - 1];
    }
}
