package energy.lux.uiservices.engineinterfaces.economic.companydashboard;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyMethanePriceSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "De eigen prijs per m3 gas van dit bedrijf, zonder energiebelasting en btw.";
    }

    @Override
    public String getEnglishDescription() {
        return "This company's own price per m3 of gas, without energy tax and VAT.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_methanePriceCompany",
                "Eigen gasprijs",
                "Own gas price",
                "tariffs",
                0,
                3,
                0.01,
                0,
                "€/m3",
                InputType.SLIDER,
                (m, gcs) -> ownPrice_eurpm3(m, getSingle(gcs)),
                (m, v, gcs) -> setOwnPrice_eurpm3(m, v, getSingle(gcs)),
                null
        ).withShown((m, gcs) -> CompanyTariffUtil.usesCarrier(getSingle(gcs), OL_EnergyCarriers.METHANE)
                && CompanyTariffUtil.hasOwnPrice(getSingle(gcs), OL_EnergyCarriers.METHANE));
    }

    // Reader
    /**
     * Gas is priced per m3 on the screen and per kWh in the model.
     */
    private static double ownPrice_eurpm3(EnergyModel em, GridConnection gc) {
        Double price_eurpkWh = CompanyTariffUtil.ownPrice_eurpkWh(gc.p_owner, OL_EnergyCarriers.METHANE);
        if (price_eurpkWh == null) {
            price_eurpkWh = CompanyTariffUtil.standardPrice_eurpkWh(em, OL_EnergyCarriers.METHANE);
        }
        return price_eurpkWh * em.avgc_data.gas_kWhpm3();
    }

    // Effect
    private static void setOwnPrice_eurpm3(EnergyModel em, double price_eurpm3, GridConnection gc) {
        CompanyTariffUtil.setOwnPrice_eurpkWh(gc, OL_EnergyCarriers.METHANE, price_eurpm3 / em.avgc_data.gas_kWhpm3());
    }
}
