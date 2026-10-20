package energy.lux.engine.holonalgorithms;

/**
 * The prices one flex asset is scheduled against: the day-ahead price with the feedback of the asset on the
 * national market, a congestion term on the load of the whole coop, and optionally the taxes its grid connection
 * pays on what it takes from the grid.
 */
public class J_VirtualMarket {
    private double[] dailyPriceCurve_eurpMWh;
    private double marketFeedback_eurpMWhpkW;
    private double congestionDeadzone_kW;
    private double congestionFactor_eurpMWhpkW;
    // The net load of the grid connection before the asset that is being scheduled; null when no taxes apply.
    private double[] gridConnectionLoad_kW;
    private double VAT_fr;
    private double energyTax_eurpMWh;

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
     * Electricity the grid connection takes from the grid costs (price + energy tax) * (1 + VAT); electricity it
     * feeds in earns the bare price. Which of the two applies is decided on the net load of the grid connection
     * itself, not on the coop: VAT is settled at the meter of the house.
     * <p>
     * The tax term replaces the self-consumption saving of the HEMS version of this algorithm, where the load it
     * was evaluated on was the house itself.
     *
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
     * The price curve with all marginal terms, which the schedulers of consumption assets and batteries steer on.
     */
    public double[] getMarginalPriceCurveUpwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        if (loadProfile_kW == null) {
            assertNoImportTaxes();
            loadProfile_kW = flexProfile_kW;
        }
        double[] loadProfileSign = this.getLoadProfileSignUpwards(loadProfile_kW);
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW, loadProfileSign);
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
        if (loadProfile_kW == null) {
            assertNoImportTaxes();
            loadProfile_kW = flexProfile_kW;
        }
        double[] loadProfileSign = this.getLoadProfileSignDownwards(loadProfile_kW);
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW, loadProfileSign);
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

    public double[] getDailyPriceCurve_eurpMWh() {
        return this.dailyPriceCurve_eurpMWh;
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

    /**
     * Without the load, the flex profile is the whole load, and the part of the grid connection's net load that
     * is the asset's own cannot be told apart. The schedulers only call it that way when market and congestion
     * are not separated.
     */
    private void assertNoImportTaxes() {
        if (this.gridConnectionLoad_kW != null) {
            throw new UnsupportedOperationException(
                    "Import taxes need the flex profile of the asset alone; schedule with separateMarketAndCongestion"
            );
        }
    }

    // The bounds differ from getLoadProfileSignDownwards.
    private double[] getLoadProfileSignUpwards(double[] loadProfile_kW) {
        double[] loadProfileSign = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            loadProfileSign[i] = (loadProfile_kW[i] >= congestionDeadzone_kW ? 1 : 0)
                    - ((-loadProfile_kW[i]) > congestionDeadzone_kW ? 1 : 0);
        }
        return loadProfileSign;
    }

    private double[] getLoadProfileSignDownwards(double[] loadProfile_kW) {
        double[] loadProfileSign = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            loadProfileSign[i] = (loadProfile_kW[i] > congestionDeadzone_kW ? 1 : 0)
                    - ((-loadProfile_kW[i]) >= congestionDeadzone_kW ? 1 : 0);
        }
        return loadProfileSign;
    }

    private double[] getCongestionTerm(double[] loadProfile_kW, double[] loadProfileSign) {
        double[] congestionTerm_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            congestionTerm_eurpMWh[i] = loadProfileSign[i]
                    * (Math.abs(loadProfile_kW[i]) - congestionDeadzone_kW)
                    * congestionFactor_eurpMWhpkW;
        }
        return congestionTerm_eurpMWh;
    }

    // Like the congestion sign: a block upwards from exactly zero is imported, a block downwards from it exported.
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
     * What importing costs on top of the price: VAT on the price and the asset's marginal market feedback, and
     * the energy tax with its VAT. Exporting adds nothing.
     */
    private double[] getImportTaxTerm(boolean[] importing, double[] marketFeedbackTerm_eurpMWh) {
        double[] importTaxTerm_eurpMWh = new double[importing.length];
        for (int i = 0; i < importing.length; i++) {
            if (importing[i]) {
                importTaxTerm_eurpMWh[i] = VAT_fr * (dailyPriceCurve_eurpMWh[i] + marketFeedbackTerm_eurpMWh[i])
                        + (1 + VAT_fr) * energyTax_eurpMWh;
            }
        }
        return importTaxTerm_eurpMWh;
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
