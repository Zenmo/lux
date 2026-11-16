package energy.lux.engine.holonalgorithms;

import java.util.List;

/**
 * A heat pump as J_HeatPumpScheduler plans it: the most heat it can make per timestep, shared by all its chains, and
 * the heat planned into each chain. The COP per timestep turns that heat into electricity. A timestep where the heat
 * pump may not run, such as a hybrid below its COP switch, has a maximum heat of 0.
 */
public class J_VirtualHeatPump {
    public final int length;
    public final double[] maxHeat_kW;
    public final double[] COP_r;
    // The scheduler places heat in steps of this much electricity, as the other schedulers place power steps.
    public final double electricPowerStep_kW;
    public final List<J_VirtualHeatChain> chains;
    public final double[][] plannedHeat_kW;

    public J_VirtualHeatPump(
            double[] maxHeat_kW,
            double[] COP_r,
            double electricPowerStep_kW,
            List<J_VirtualHeatChain> chains
    ) {
        this.length = maxHeat_kW.length;
        this.maxHeat_kW = maxHeat_kW;
        this.COP_r = COP_r;
        this.electricPowerStep_kW = electricPowerStep_kW;
        this.chains = chains;
        this.plannedHeat_kW = new double[chains.size()][this.length];
        this.assertLengths();
        this.assertCOPWhereHeatPumpRuns();
        if (!(electricPowerStep_kW > 0)) {
            throw new IllegalArgumentException("The power step of a heat pump must be above 0, got " + electricPowerStep_kW);
        }
    }

    public double[] getPlannedHeat_kW(J_VirtualHeatChain chain) {
        return this.plannedHeat_kW[this.chains.indexOf(chain)];
    }

    public double getRoom_kW(int timeStep) {
        double planned_kW = 0;
        for (double[] chainHeat_kW : this.plannedHeat_kW) {
            planned_kW += chainHeat_kW[timeStep];
        }
        return this.maxHeat_kW[timeStep] - planned_kW;
    }

    public double getHeatStep_kW(int timeStep) {
        return this.electricPowerStep_kW * this.COP_r[timeStep];
    }

    public double[] getElectricProfile_kW() {
        double[] electricProfile_kW = new double[this.length];
        for (double[] chainHeat_kW : this.plannedHeat_kW) {
            for (int i = 0; i < this.length; i++) {
                if (chainHeat_kW[i] > 0) {
                    electricProfile_kW[i] += chainHeat_kW[i] / this.COP_r[i];
                }
            }
        }
        return electricProfile_kW;
    }

    private void assertLengths() {
        if (this.COP_r.length != this.length) {
            throw new IllegalArgumentException(String.format(
                    "COP_r has %d timesteps, maxHeat_kW %d",
                    this.COP_r.length,
                    this.length
            ));
        }
        for (J_VirtualHeatChain chain : this.chains) {
            if (chain.length != this.length) {
                throw new IllegalArgumentException(String.format(
                        "A heat chain has %d timesteps, the heat pump %d",
                        chain.length,
                        this.length
                ));
            }
        }
    }

    private void assertCOPWhereHeatPumpRuns() {
        for (int i = 0; i < this.length; i++) {
            if (this.maxHeat_kW[i] > 0 && !(this.COP_r[i] > 0)) {
                throw new IllegalArgumentException(String.format(
                        "The heat pump may run in timestep %d but has a COP of %s",
                        i,
                        this.COP_r[i]
                ));
            }
        }
    }
}
