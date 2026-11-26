package energy.lux.engine.holonalgorithms;

import lombok.Getter;

/**
 * The prices one flex asset is scheduled against: the day-ahead price with the feedback of the asset on the
 * national market, a congestion term on the load of the whole coop, and optionally the taxes and the time of use
 * tariff its grid connection pays on what it takes from the grid.
 */
public class J_VirtualMarket {
    // A net load this close to zero counts as zero. A step that was shortened to end on zero lands there up to
    // rounding, and the next step from it should be priced on the other side, not cut to a sliver.
    private static final double zeroNetLoadMargin_kW = 1e-9;
    // A move this small is priced at the load it starts from; averaging over it would only divide rounding by it.
    private static final double negligibleMove_kW = 1e-9;

    @Getter
    private double[] dailyPriceCurve_eurpMWh;
    private double marketFeedback_eurpMWhpkW;
    private double congestionDeadzone_kW;
    private double congestionFactor_eurpMWhpkW;
    // The net load of the grid connection before the asset that is being scheduled; null when no taxes apply.
    private double[] gridConnectionLoad_kW;
    private double VAT_fr;
    private double energyTax_eurpMWh;
    // Null when no time of use tariff applies.
    private double[] timeOfUseTariff_eurpMWh;

    public J_VirtualMarket(
            double[] dailyPriceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW,
            double congestionDeadzone_kW,
            double congestionFactor_eurpMWhpkW
    ) {
        this.dailyPriceCurve_eurpMWh = dailyPriceCurve_eurpMWh;
        this.marketFeedback_eurpMWhpkW = marketFeedback_eurpMWhpkW;
        this.congestionDeadzone_kW = congestionDeadzone_kW;
        this.congestionFactor_eurpMWhpkW = congestionFactor_eurpMWhpkW;
    }

    /**
     * Electricity the grid connection takes from the grid costs (price + energy tax) * (1 + VAT);
     * electricity it feeds in earns the bare price.
     * Which of the two applies is decided on the net load of the grid connection itself, not on the coop.
     * @param gridConnectionLoad_kW the forecast net load of the grid connection without the asset being
     *                              scheduled; the asset's own profile is the flex profile of the price curves.
     */
    public void setImportTaxes(double[] gridConnectionLoad_kW, double VAT_fr, double energyTax_eurpMWh) {
        if (gridConnectionLoad_kW.length != this.dailyPriceCurve_eurpMWh.length) {
            throw new IllegalArgumentException(String.format(
                    "The grid connection load has %d timesteps, the price curve %d",
                    gridConnectionLoad_kW.length,
                    this.dailyPriceCurve_eurpMWh.length
            ));
        }
        this.gridConnectionLoad_kW = gridConnectionLoad_kW.clone();
        this.VAT_fr = VAT_fr;
        this.energyTax_eurpMWh = energyTax_eurpMWh;
    }

    /**
     * A grid operator tariff that varies over the day. Like the energy tax it is charged, with VAT, only on what the
     * grid connection takes from the grid; feeding in earns nothing of it. Needs the grid connection load of
     * {@link #setImportTaxes} to know when the grid connection imports.
     */
    public void setTimeOfUseTariff(double[] timeOfUseTariff_eurpMWh) {
        if (this.gridConnectionLoad_kW == null) {
            throw new IllegalStateException("Set the import taxes first: the tariff needs the grid connection load");
        }
        if (timeOfUseTariff_eurpMWh.length != this.dailyPriceCurve_eurpMWh.length) {
            throw new IllegalArgumentException(String.format(
                    "The time of use tariff has %d timesteps, the price curve %d",
                    timeOfUseTariff_eurpMWh.length,
                    this.dailyPriceCurve_eurpMWh.length
            ));
        }
        this.timeOfUseTariff_eurpMWh = timeOfUseTariff_eurpMWh.clone();
    }

    /**
     * The price curve with all marginal terms, which the schedulers of consumption assets and batteries steer on.
     * A move up is priced at the loads it starts from.
     */
    public double[] getMarginalPriceCurveUpwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        return this.getMarginalPriceCurveUpwards(flexProfile_kW, loadProfile_kW, new double[flexProfile_kW.length]);
    }

    /**
     * As getMarginalPriceCurveUpwards, for moves of a known size, which are priced along their whole path:
     * <ul>
     *   <li>A move that carries the grid connection over zero net load is priced by the share of it on each side: the
     *   part below zero earns back the export price, the part above it costs the import price. This is for moves that
     *   cannot stop on zero, such as an EV that jumps to its minimum power.</li>
     *   <li>The congestion term is averaged over the move of the coop load, so a move that crosses the deadzone pays
     *   for its part beyond it.</li>
     * </ul>
     *
     * @param step_kW the size of the next move in each timestep; 0 prices it at the loads it starts from.
     */
    public double[] getMarginalPriceCurveUpwards(double[] flexProfile_kW, double[] loadProfile_kW, double[] step_kW) {
        double[] congestionTerm_eurpMWh = this.getCongestionTermUpwards(loadProfile_kW, step_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);
        double[] importShare_fr = this.getImportSharesUpwards(flexProfile_kW, step_kW);
        double[] importTaxTerm_eurpMWh = this.getImportTaxTerm(importShare_fr, marketFeedbackTerm_eurpMWh);

        double[] marginalPriceCurveUpwards_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            marginalPriceCurveUpwards_eurpMWh[i] = dailyPriceCurve_eurpMWh[i]
                    + importTaxTerm_eurpMWh[i]
                    + congestionTerm_eurpMWh[i]
                    + marketFeedbackTerm_eurpMWh[i];
        }
        return marginalPriceCurveUpwards_eurpMWh;
    }

    /**
     * The price curve with all marginal terms, which the schedulers of production assets and batteries steer on.
     * A move down is priced at the loads it starts from.
     */
    public double[] getMarginalPriceCurveDownwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        return this.getMarginalPriceCurveDownwards(flexProfile_kW, loadProfile_kW, new double[flexProfile_kW.length]);
    }

    /**
     * The mirror image of getMarginalPriceCurveUpwards for moves of a known size.
     *
     * @param step_kW the size of the next move down in each timestep, as a positive number; 0 prices it at the loads
     *                it starts from.
     */
    public double[] getMarginalPriceCurveDownwards(double[] flexProfile_kW, double[] loadProfile_kW, double[] step_kW) {
        double[] congestionTerm_eurpMWh = this.getCongestionTermDownwards(loadProfile_kW, step_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);
        double[] importShare_fr = this.getImportSharesDownwards(flexProfile_kW, step_kW);
        double[] importTaxTerm_eurpMWh = this.getImportTaxTerm(importShare_fr, marketFeedbackTerm_eurpMWh);

        double[] marginalPriceCurveDownwards_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            marginalPriceCurveDownwards_eurpMWh[i] = dailyPriceCurve_eurpMWh[i]
                    + importTaxTerm_eurpMWh[i]
                    + congestionTerm_eurpMWh[i]
                    + marketFeedbackTerm_eurpMWh[i];
        }
        return marginalPriceCurveDownwards_eurpMWh;
    }

    /**
     * The price curve with only the market feedback of the flex profile, no congestion and no taxes. This is the
     * curve that is passed on to the next asset scheduler.
     */
    public double[] getMarketFeedbackDailyPriceCurve_eurpMWh(double[] flexProfile_kW) {
        double[] marketFeedbackTerm_eurpMWh = this.getActualMarketFeedbackTerm(flexProfile_kW);

        double[] priceCurve_eurpMWh = new double[flexProfile_kW.length];
        for (int i = 0; i < flexProfile_kW.length; i++) {
            priceCurve_eurpMWh[i] = dailyPriceCurve_eurpMWh[i] + marketFeedbackTerm_eurpMWh[i];
        }
        return priceCurve_eurpMWh;
    }

    // A move up from each load, priced by the congestion term along its whole path.
    private double[] getCongestionTermUpwards(double[] loadProfile_kW, double[] step_kW) {
        double[] congestionTerm_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            congestionTerm_eurpMWh[i] =
                    this.getAverageCongestionTerm_eurpMWh(loadProfile_kW[i], loadProfile_kW[i] + step_kW[i]);
        }
        return congestionTerm_eurpMWh;
    }

    private double[] getCongestionTermDownwards(double[] loadProfile_kW, double[] step_kW) {
        double[] congestionTerm_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            congestionTerm_eurpMWh[i] =
                    this.getAverageCongestionTerm_eurpMWh(loadProfile_kW[i], loadProfile_kW[i] - step_kW[i]);
        }
        return congestionTerm_eurpMWh;
    }

    /**
     * The congestion term averaged over a move from one load to another. The term rises by the congestion factor for
     * every kW beyond the deadzone, so a move of a few tenths of a kW changes it by hundreds of EUR/MWh. Priced only
     * at the load it starts from, a move that crosses the deadzone would look free of congestion, and the next
     * scheduler would see the overshoot it leaves as a gain to undo.
     */
    private double getAverageCongestionTerm_eurpMWh(double startLoad_kW, double endLoad_kW) {
        double move_kW = endLoad_kW - startLoad_kW;
        if (Math.abs(move_kW) < negligibleMove_kW) {
            return this.getCongestionTerm_eurpMWh(startLoad_kW);
        }
        return (this.getIntegratedCongestionTerm(endLoad_kW) - this.getIntegratedCongestionTerm(startLoad_kW)) / move_kW;
    }

    // The term at one load: what the next kW beyond the deadzone costs, or earns back below minus the deadzone.
    private double getCongestionTerm_eurpMWh(double load_kW) {
        double aboveDeadzone_kW = Math.max(0, load_kW - this.congestionDeadzone_kW);
        double belowMinusDeadzone_kW = Math.max(0, -load_kW - this.congestionDeadzone_kW);
        return (aboveDeadzone_kW - belowMinusDeadzone_kW) * this.congestionFactor_eurpMWhpkW;
    }

    // The integral of getCongestionTerm_eurpMWh from 0 to this load, in EUR/MWh times kW.
    private double getIntegratedCongestionTerm(double load_kW) {
        double aboveDeadzone_kW = Math.max(0, load_kW - this.congestionDeadzone_kW);
        double belowMinusDeadzone_kW = Math.max(0, -load_kW - this.congestionDeadzone_kW);
        return 0.5 * (aboveDeadzone_kW * aboveDeadzone_kW + belowMinusDeadzone_kW * belowMinusDeadzone_kW)
                * this.congestionFactor_eurpMWhpkW;
    }

    // Without a grid connection load nothing counts as imported.
    private double[] getImportSharesUpwards(double[] flexProfile_kW, double[] step_kW) {
        double[] importShare_fr = new double[flexProfile_kW.length];
        if (this.gridConnectionLoad_kW == null) {
            return importShare_fr;
        }
        for (int i = 0; i < flexProfile_kW.length; i++) {
            importShare_fr[i] = importShareUpwards(this.gridConnectionLoad_kW[i] + flexProfile_kW[i], step_kW[i]);
        }
        return importShare_fr;
    }

    private double[] getImportSharesDownwards(double[] flexProfile_kW, double[] step_kW) {
        double[] importShare_fr = new double[flexProfile_kW.length];
        if (this.gridConnectionLoad_kW == null) {
            return importShare_fr;
        }
        for (int i = 0; i < flexProfile_kW.length; i++) {
            importShare_fr[i] = importShareDownwards(this.gridConnectionLoad_kW[i] + flexProfile_kW[i], step_kW[i]);
        }
        return importShare_fr;
    }

    // The share of a move up from this net load that ends up above zero. A move up from exactly zero is imported.
    private static double importShareUpwards(double netLoad_kW, double step_kW) {
        if (netLoad_kW >= -zeroNetLoadMargin_kW) {
            return 1.0;
        }
        double importedPart_kW = netLoad_kW + step_kW;
        if (step_kW <= 0 || importedPart_kW <= zeroNetLoadMargin_kW) {
            return 0.0;
        }
        return importedPart_kW / step_kW;
    }

    // The share of a move down from this net load that is taken off import. A move down from exactly zero is exported.
    private static double importShareDownwards(double netLoad_kW, double step_kW) {
        if (netLoad_kW <= zeroNetLoadMargin_kW) {
            return 0.0;
        }
        if (step_kW <= netLoad_kW) {
            return 1.0;
        }
        return netLoad_kW / step_kW;
    }

    /**
     * How far the flex asset may move up in this timestep before its grid connection, which feeds in, starts to take
     * from the grid. The marginal price curves price a whole step on the side of zero it starts on, so a step that
     * crossed zero would be priced wrongly for its part on the other side.
     *
     * @param flexPower_kW what the asset being scheduled adds in this timestep, as in the flex profile
     * @return infinite when the grid connection takes from the grid already, or when no grid connection load is set
     */
    public double getRoomUpToZeroNetLoad_kW(int timeStep, double flexPower_kW) {
        if (this.gridConnectionLoad_kW == null) {
            return Double.POSITIVE_INFINITY;
        }
        double netLoad_kW = this.gridConnectionLoad_kW[timeStep] + flexPower_kW;
        if (netLoad_kW >= -zeroNetLoadMargin_kW) {
            return Double.POSITIVE_INFINITY;
        }
        return -netLoad_kW;
    }

    /**
     * The mirror image of getRoomUpToZeroNetLoad_kW: how far the flex asset may move down before its grid connection,
     * which takes from the grid, starts to feed in.
     */
    public double getRoomDownToZeroNetLoad_kW(int timeStep, double flexPower_kW) {
        if (this.gridConnectionLoad_kW == null) {
            return Double.POSITIVE_INFINITY;
        }
        double netLoad_kW = this.gridConnectionLoad_kW[timeStep] + flexPower_kW;
        if (netLoad_kW <= zeroNetLoadMargin_kW) {
            return Double.POSITIVE_INFINITY;
        }
        return netLoad_kW;
    }

    /**
     * What importing costs on top of the price:
     *  1. VAT on the original price and the asset's marginal market feedback
     *  2. The energy tax and the time of use tariff, with their VAT.
     *  Exporting adds nothing, so a move that is partly exported pays it only on its imported share.
     */
    private double[] getImportTaxTerm(double[] importShare_fr, double[] marketFeedbackTerm_eurpMWh) {
        double[] importTaxTerm_eurpMWh = new double[importShare_fr.length];
        for (int i = 0; i < importShare_fr.length; i++) {
            importTaxTerm_eurpMWh[i] = importShare_fr[i] * (
                    VAT_fr * (dailyPriceCurve_eurpMWh[i] + marketFeedbackTerm_eurpMWh[i])
                    + (1 + VAT_fr) * (energyTax_eurpMWh + this.getTimeOfUseTariff_eurpMWh(i))
            );
        }
        return importTaxTerm_eurpMWh;
    }

    private double getTimeOfUseTariff_eurpMWh(int timeStep) {
        return this.timeOfUseTariff_eurpMWh == null ? 0.0 : this.timeOfUseTariff_eurpMWh[timeStep];
    }

    // The marginal market feedback carries a factor 2 from the derivative.
    private double[] getMarginalMarketFeedbackTerm(double[] flexProfile_kW) {
        double[] marketFeedbackTerm_eurpMWh = new double[flexProfile_kW.length];
        for (int i = 0; i < flexProfile_kW.length; i++) {
            marketFeedbackTerm_eurpMWh[i] = 2 * flexProfile_kW[i] * marketFeedback_eurpMWhpkW;
        }
        return marketFeedbackTerm_eurpMWh;
    }

    private double[] getActualMarketFeedbackTerm(double[] flexProfile_kW) {
        double[] marketFeedbackTerm_eurpMWh = new double[flexProfile_kW.length];
        for (int i = 0; i < flexProfile_kW.length; i++) {
            marketFeedbackTerm_eurpMWh[i] = flexProfile_kW[i] * marketFeedback_eurpMWhpkW;
        }
        return marketFeedbackTerm_eurpMWh;
    }
}
