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

public class CompanyHydrogenTariffRadioButton implements I_InputDefImplementation {
    private static final int STANDARD_PRICE = 0;
    private static final int OWN_PRICE = 1;

    @Override
    public String getDutchDescription() {
        return "Kies of dit bedrijf de standaardprijs van het gebied betaalt of een eigen prijs. "
                + "De prijs is zonder energiebelasting en btw.";
    }

    @Override
    public String getEnglishDescription() {
        return "Choose whether this company pays the standard price of the area or a price of its own. "
                + "The price is without energy tax and VAT.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "rb_hydrogenTariffCompany",
                "Waterstofprijs",
                "Hydrogen price",
                "tariffs",
                STANDARD_PRICE,
                InputType.ENUM,
                (m, gcs) -> CompanyTariffUtil.hasOwnPrice(getSingle(gcs), OL_EnergyCarriers.HYDROGEN) ? OWN_PRICE : STANDARD_PRICE,
                (m, v, gcs) -> setOwnPrice(m, getSingle(gcs), Math.round(v) == OWN_PRICE),
                List.of("Standaardprijs", "Eigen prijs")
        ).withShown((m, gcs) -> CompanyTariffUtil.usesCarrier(getSingle(gcs), OL_EnergyCarriers.HYDROGEN));
    }

    // Effect
    /**
     * An own price starts at the standard price of the area.
     */
    private static void setOwnPrice(EnergyModel em, GridConnection gc, boolean own) {
        if (own == CompanyTariffUtil.hasOwnPrice(gc, OL_EnergyCarriers.HYDROGEN)) {
            return;
        }
        CompanyTariffUtil.setOwnPrice_eurpkWh(
                gc,
                OL_EnergyCarriers.HYDROGEN,
                own ? CompanyTariffUtil.standardPrice_eurpkWh(em, OL_EnergyCarriers.HYDROGEN) : null
        );
    }
}
