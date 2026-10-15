package energy.lux.uiservices.engineinterfaces.economic.companydashboard;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyElectricityFeedinPriceSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "De vaste prijs per kWh die dit bedrijf krijgt voor de stroom die het teruglevert. "
                + "Over teruglevering telt de grafiek geen energiebelasting en btw.";
    }

    @Override
    public String getEnglishDescription() {
        return "The fixed price per kWh this company gets for the electricity it feeds back in. "
                + "The chart counts no energy tax and VAT on what is fed back in.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_electricityFeedinPriceCompany",
                "Vaste prijs teruglevering",
                "Fixed price feed-in",
                "tariffs",
                0,
                1,
                0.001,
                0,
                "€/kWh",
                InputType.SLIDER,
                (m, gcs) -> fixedPrice_eurpkWh(m, getSingle(gcs)),
                (m, v, gcs) -> CompanyTariffUtil.setOwnElectricityFeedinPrice_eurpkWh(getSingle(gcs), v),
                null
        ).withShown((m, gcs) -> CompanyTariffUtil.hasOwnPrice(getSingle(gcs), OL_EnergyCarriers.ELECTRICITY));
    }

    // Reader
    private static double fixedPrice_eurpkWh(EnergyModel em, GridConnection gc) {
        Double price_eurpkWh = CompanyTariffUtil.ownFeedinPrice_eurpkWh(gc.p_owner, OL_EnergyCarriers.ELECTRICITY);
        return price_eurpkWh != null ? price_eurpkWh : CompanyTariffUtil.standardPrice_eurpkWh(em, OL_EnergyCarriers.ELECTRICITY);
    }
}
