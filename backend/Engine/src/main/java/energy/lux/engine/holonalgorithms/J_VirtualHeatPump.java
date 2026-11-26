package energy.lux.engine.holonalgorithms;

import java.util.List;

/**
 * A heat pump as J_HeatPumpScheduler plans it: the heat planned into each of its chains, which share the electricity
 * its compressor can take per timestep. maxHeat_kW and COP_r are those of the heat pump itself, at the output
 * temperature of the space heating. A chain with a COP of its own, such as the hot water chain, turns that
 * electricity into heat at its own COP, so a kWh of hot water takes more of the compressor than a kWh of space heating.
 * A timestep where the heat pump may not run, such as a hybrid below its COP switch, has a maximum heat of 0.
 */
public class J_VirtualHeatPump {
    public final int length;
    public final double[] maxHeat_kW;
    public final double[] COP_r;
    // The scheduler places heat in steps of this much electricity, as the other schedulers place power steps.
    public final double electricPowerStep_kW;
    public final List<J_VirtualHeatChain> chains;
    public final double[][] plannedHeat_kW;
    private final double[] maxElectricity_kW;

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
        this.maxElectricity_kW = this.calculateMaxElectricity_kW();
    }

    public double[] getPlannedHeat_kW(J_VirtualHeatChain chain) {
        return this.plannedHeat_kW[this.chains.indexOf(chain)];
    }

    public double getCOP_r(int chainIndex, int timeStep) {
        double[] chainCOP_r = this.chains.get(chainIndex).COP_r;
        return chainCOP_r == null ? this.COP_r[timeStep] : chainCOP_r[timeStep];
    }

    /**
     * The heat the chain can still get in this timestep: the electricity the other heat leaves, at the COP of the
     * chain.
     */
    public double getRoom_kW(int chainIndex, int timeStep) {
        double room_kW = this.maxElectricity_kW[timeStep] - this.getPlannedElectricity_kW(timeStep);
        return room_kW * this.getCOP_r(chainIndex, timeStep);
    }

    public double getHeatStep_kW(int chainIndex, int timeStep) {
        return this.electricPowerStep_kW * this.getCOP_r(chainIndex, timeStep);
    }

    public double[] getElectricProfile_kW() {
        double[] electricProfile_kW = new double[this.length];
        for (int i = 0; i < this.length; i++) {
            electricProfile_kW[i] = this.getPlannedElectricity_kW(i);
        }
        return electricProfile_kW;
    }

    private double getPlannedElectricity_kW(int timeStep) {
        double electricity_kW = 0;
        for (int c = 0; c < this.chains.size(); c++) {
            double heat_kW = this.plannedHeat_kW[c][timeStep];
            if (heat_kW > 0) {
                electricity_kW += heat_kW / this.getCOP_r(c, timeStep);
            }
        }
        return electricity_kW;
    }

    private double[] calculateMaxElectricity_kW() {
        double[] maxElectricity_kW = new double[this.length];
        for (int i = 0; i < this.length; i++) {
            maxElectricity_kW[i] = this.maxHeat_kW[i] > 0 ? this.maxHeat_kW[i] / this.COP_r[i] : 0;
        }
        return maxElectricity_kW;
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
            if (this.maxHeat_kW[i] > 0) {
                assertCOPAboveZero(this.COP_r[i], i);
                for (int c = 0; c < this.chains.size(); c++) {
                    assertCOPAboveZero(this.getCOP_r(c, i), i);
                }
            }
        }
    }

    private static void assertCOPAboveZero(double COP_r, int timeStep) {
        if (!(COP_r > 0)) {
            throw new IllegalArgumentException(String.format(
                    "The heat pump may run in timestep %d but has a COP of %s",
                    timeStep,
                    COP_r
            ));
        }
    }
}
