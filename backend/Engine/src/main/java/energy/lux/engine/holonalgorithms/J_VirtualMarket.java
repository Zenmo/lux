package energy.lux.engine.holonalgorithms;

import lombok.Getter;

/**
 * The prices one flex asset is scheduled against: the day-ahead price with the feedback of the asset on the
 * national market, a congestion term on the load of the whole coop, and optionally the taxes and the time of use
 * tariff its grid connection pays on what it takes from the grid.
 */
public class J_VirtualMarket {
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
     */
    public double[] getMarginalPriceCurveUpwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);
        boolean[] importing = this.isImportingUpwards(flexProfile_kW);
        double[] importTaxTerm_eurpMWh = this.getImportTaxTerm(importing, marketFeedbackTerm_eurpMWh);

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
     */
    public double[] getMarginalPriceCurveDownwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);
        boolean[] importing = this.isImportingDownwards(flexProfile_kW);
        double[] importTaxTerm_eurpMWh = this.getImportTaxTerm(importing, marketFeedbackTerm_eurpMWh);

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

    private double[] getCongestionSign(double[] loadProfile_kW) {
        double[] congestionSign = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            congestionSign[i] = (loadProfile_kW[i] > congestionDeadzone_kW ? 1 : 0)
                    - ((-loadProfile_kW[i]) > congestionDeadzone_kW ? 1 : 0);
        }
        return congestionSign;
    }

    private double[] getCongestionTerm(double[] loadProfile_kW) {
        double[] congestionSign = this.getCongestionSign(loadProfile_kW);
        double[] congestionTerm_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            congestionTerm_eurpMWh[i] = congestionSign[i]
                    * (Math.abs(loadProfile_kW[i]) - congestionDeadzone_kW)
                    * congestionFactor_eurpMWhpkW;
        }
        return congestionTerm_eurpMWh;
    }

    private boolean[] isImportingUpwards(double[] flexProfile_kW) {
        boolean[] importing = new boolean[flexProfile_kW.length];
        if (this.gridConnectionLoad_kW == null) {
            return importing;
        }
        for (int i = 0; i < flexProfile_kW.length; i++) {
            importing[i] = this.gridConnectionLoad_kW[i] + flexProfile_kW[i] >= 0;
        }
        return importing;
    }

    private boolean[] isImportingDownwards(double[] flexProfile_kW) {
        boolean[] importing = new boolean[flexProfile_kW.length];
        if (this.gridConnectionLoad_kW == null) {
            return importing;
        }
        for (int i = 0; i < flexProfile_kW.length; i++) {
            importing[i] = this.gridConnectionLoad_kW[i] + flexProfile_kW[i] > 0;
        }
        return importing;
    }

    /**
     * What importing costs on top of the price:
     *  1. VAT on the original price and the asset's marginal market feedback
     *  2. The energy tax and the time of use tariff, with their VAT.
     *  Exporting adds nothing.
     */
    private double[] getImportTaxTerm(boolean[] importing, double[] marketFeedbackTerm_eurpMWh) {
        double[] importTaxTerm_eurpMWh = new double[importing.length];
        for (int i = 0; i < importing.length; i++) {
            if (importing[i]) {
                importTaxTerm_eurpMWh[i] = VAT_fr * (dailyPriceCurve_eurpMWh[i] + marketFeedbackTerm_eurpMWh[i])
                        + (1 + VAT_fr) * (energyTax_eurpMWh + this.getTimeOfUseTariff_eurpMWh(i));
            }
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
