package energy.lux.uiservices.engineinterfaces.economic.companydashboard;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyPetroleumFuelPriceSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "De eigen prijs per kWh diesel of benzine van dit bedrijf, zonder energiebelasting en btw.";
    }

    @Override
    public String getEnglishDescription() {
        return "This company's own price per kWh of diesel or petrol, without energy tax and VAT.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "sl_petroleumFuelPriceCompany",
                "Eigen brandstofprijs",
                "Own fuel price",
                "tariffs",
                0,
                1,
                0.001,
                0,
                "€/kWh",
                InputType.SLIDER,
                (m, gcs) -> ownPrice_eurpkWh(m, getSingle(gcs)),
                (m, v, gcs) -> CompanyTariffUtil.setOwnPrice_eurpkWh(getSingle(gcs), OL_EnergyCarriers.PETROLEUM_FUEL, v),
                null
        ).withShown((m, gcs) -> CompanyTariffUtil.usesCarrier(getSingle(gcs), OL_EnergyCarriers.PETROLEUM_FUEL)
                && CompanyTariffUtil.hasOwnPrice(getSingle(gcs), OL_EnergyCarriers.PETROLEUM_FUEL));
    }

    // Reader
    private static double ownPrice_eurpkWh(EnergyModel em, GridConnection gc) {
        Double price_eurpkWh = CompanyTariffUtil.ownPrice_eurpkWh(gc.p_owner, OL_EnergyCarriers.PETROLEUM_FUEL);
        return price_eurpkWh != null ? price_eurpkWh : CompanyTariffUtil.standardPrice_eurpkWh(em, OL_EnergyCarriers.PETROLEUM_FUEL);
    }
}
