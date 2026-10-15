package energy.lux.uiservices.engineinterfaces.economic.companydashboard;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyElectricityTariffRadioButton implements I_InputDefImplementation {
    private static final int HOURLY_MARKET_PRICE = 0;
    private static final int FIXED_PRICE = 1;

    @Override
    public String getDutchDescription() {
        return "Kies of dit bedrijf de uurprijs van de markt betaalt of een vaste prijs per kWh. "
                + "De prijs is zonder energiebelasting en btw; die telt de grafiek er zelf bij.";
    }

    @Override
    public String getEnglishDescription() {
        return "Choose whether this company pays the hourly market price or a fixed price per kWh. "
                + "The price is without energy tax and VAT; the chart adds those.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "rb_electricityTariffCompany",
                "Elektriciteitsprijs",
                "Electricity price",
                "tariffs",
                HOURLY_MARKET_PRICE,
                InputType.ENUM,
                (m, gcs) -> CompanyTariffUtil.hasOwnPrice(getSingle(gcs), OL_EnergyCarriers.ELECTRICITY) ? FIXED_PRICE : HOURLY_MARKET_PRICE,
                (m, v, gcs) -> setFixedPrice(m, getSingle(gcs), Math.round(v) == FIXED_PRICE),
                List.of("Uurprijs van de markt", "Vaste prijs")
        );
    }

    // Effect
    /**
     * A fixed price starts at the average market price of the year, for what is taken and for what is fed
     * back in alike. Going back to the market price takes both away.
     */
    private static void setFixedPrice(EnergyModel em, GridConnection gc, boolean fixed) {
        if (fixed == CompanyTariffUtil.hasOwnPrice(gc, OL_EnergyCarriers.ELECTRICITY)) {
            return;
        }
        Double price_eurpkWh = null;
        if (fixed) {
            // Rounded to the step of the price sliders.
            price_eurpkWh = Math.round(CompanyTariffUtil.standardPrice_eurpkWh(em, OL_EnergyCarriers.ELECTRICITY) * 1000) / 1000.0;
        }
        CompanyTariffUtil.setOwnPrice_eurpkWh(gc, OL_EnergyCarriers.ELECTRICITY, price_eurpkWh);
        CompanyTariffUtil.setOwnElectricityFeedinPrice_eurpkWh(gc, price_eurpkWh);
    }
}
