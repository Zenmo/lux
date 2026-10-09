package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

/**
 * J_Market
 */
public class J_Market {
    private double[] dailyPriceCurve_eurpMWh;
    private double marketFeedback_eurpMWhpkW;
    private double selfConsumptionSaving_eurpMWh;
    private double congestionDeadzone_kW;
    private double congestionFactor_eurpMWhpkW;

    public J_Market(
            double[] dailyPriceCurve_eurpMWh,
            double marketFeedback_eurpMWhpkW,
            double selfConsumptionSaving_eurpMWh,
            double congestionDeadzone_kW,
            double congestionFactor_eurpMWhpkW
    ) {
        this.dailyPriceCurve_eurpMWh = dailyPriceCurve_eurpMWh;
        this.marketFeedback_eurpMWhpkW = marketFeedback_eurpMWhpkW;
        this.selfConsumptionSaving_eurpMWh = selfConsumptionSaving_eurpMWh;
        this.congestionDeadzone_kW = congestionDeadzone_kW;
        this.congestionFactor_eurpMWhpkW = congestionFactor_eurpMWhpkW;
    }

    /**
     * The price curve with all marginal terms, which the schedulers of consumption assets and batteries steer on.
     */
    public double[] getMarginalPriceCurveUpwards(double[] flexProfile_kW, double[] loadProfile_kW) {
        if (loadProfile_kW == null) {
            loadProfile_kW = flexProfile_kW;
        }
        double[] loadProfileSign = this.getLoadProfileSignUpwards(loadProfile_kW);
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW, loadProfileSign);
        double[] selfConsumptionTerm_eurpMWh = this.getSelfConsumptionTerm(loadProfile_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);

        double[] marginalPriceCurveUpwards_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            marginalPriceCurveUpwards_eurpMWh[i] = dailyPriceCurve_eurpMWh[i]
                    + selfConsumptionTerm_eurpMWh[i]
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
            loadProfile_kW = flexProfile_kW;
        }
        double[] loadProfileSign = this.getLoadProfileSignDownwards(loadProfile_kW);
        double[] congestionTerm_eurpMWh = this.getCongestionTerm(loadProfile_kW, loadProfileSign);
        double[] selfConsumptionTerm_eurpMWh = this.getSelfConsumptionTerm(loadProfile_kW);
        double[] marketFeedbackTerm_eurpMWh = this.getMarginalMarketFeedbackTerm(flexProfile_kW);

        double[] marginalPriceCurveDownwards_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            marginalPriceCurveDownwards_eurpMWh[i] = dailyPriceCurve_eurpMWh[i]
                    + selfConsumptionTerm_eurpMWh[i]
                    + congestionTerm_eurpMWh[i]
                    + marketFeedbackTerm_eurpMWh[i];
        }
        return marginalPriceCurveDownwards_eurpMWh;
    }

    public double[] getDailyPriceCurve_eurpMWh() {
        return this.dailyPriceCurve_eurpMWh;
    }

    /**
     * The price curve with only the market feedback of the flex profile, no congestion. This is the curve that is
     * passed on to the next asset scheduler.
     */
    public double[] getMarketFeedbackDailyPriceCurve_eurpMWh(double[] flexProfile_kW) {
        double[] marketFeedbackTerm_eurpMWh = this.getActualMarketFeedbackTerm(flexProfile_kW);

        double[] priceCurve_eurpMWh = new double[flexProfile_kW.length];
        for (int i = 0; i < flexProfile_kW.length; i++) {
            priceCurve_eurpMWh[i] = dailyPriceCurve_eurpMWh[i] + marketFeedbackTerm_eurpMWh[i];
        }
        return priceCurve_eurpMWh;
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

    private double[] getSelfConsumptionTerm(double[] loadProfile_kW) {
        double[] selfConsumptionTerm_eurpMWh = new double[loadProfile_kW.length];
        for (int i = 0; i < loadProfile_kW.length; i++) {
            selfConsumptionTerm_eurpMWh[i] = selfConsumptionSaving_eurpMWh * (loadProfile_kW[i] >= 0 ? 1 : 0);
        }
        return selfConsumptionTerm_eurpMWh;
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
