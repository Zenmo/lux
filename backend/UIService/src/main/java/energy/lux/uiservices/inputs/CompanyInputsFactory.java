package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyElectricityDeliveryPriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyElectricityFeedinPriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyElectricityTariffRadioButton;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyHeatPriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyHeatTariffRadioButton;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyHydrogenPriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyHydrogenTariffRadioButton;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyMethanePriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyMethaneTariffRadioButton;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyPetroleumFuelPriceSlider;
import energy.lux.uiservices.engineinterfaces.economic.companydashboard.CompanyPetroleumFuelTariffRadioButton;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.CompanyBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardElectricityReductionSlider;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardPVSlider;
import energy.lux.uiservices.engineinterfaces.grid.DashboardDeliveryCapacitySlider;
import energy.lux.uiservices.engineinterfaces.grid.DashboardFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.DashboardHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.mobility.companydashboard.DashboardMobilityReductionSlider;
import energy.lux.uiservices.engineinterfaces.mobility.companydashboard.DashboardSmartChargingCheckbox;
import energy.lux.uiservices.scenarios.VehicleScenario;
import java.util.ArrayList;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyInputsFactory {

    public CompanyInputs create() {
        List<InputDef> inputObjects = new ArrayList<>();
        inputObjects.addAll(gridInputs());
        inputObjects.addAll(electricityInputs());
        inputObjects.addAll(heatInputs());
        inputObjects.addAll(mobilityInputs());
        inputObjects.addAll(tariffInputs());
        return new CompanyInputs(inputObjects);
    }

    protected List<InputDef> gridInputs() {
        return List.of(
                new DashboardDeliveryCapacitySlider().getInputDefWithDescriptions(),
                new DashboardFeedinCapacitySlider().getInputDefWithDescriptions(),
                new DashboardCurtailmentCheckbox().getInputDefWithDescriptions()
        );
    }

    protected List<InputDef> electricityInputs() {
        return List.of(
                new DashboardPVSlider().getInputDefWithDescriptions(),
                new CompanyBatterySlider().getInputDefWithDescriptions(),
                new DashboardElectricityReductionSlider().getInputDefWithDescriptions()
        );
    }

    protected List<InputDef> heatInputs() {
        return List.of(
                new CompanyHeatingSystemsRadioButton().getInputDefWithDescriptions(),
                new DashboardHeatReductionSlider().getInputDefWithDescriptions()
        );
    }

    protected List<InputDef> mobilityInputs() {
        List<InputDef> out = new ArrayList<>();
        out.add(new DashboardMobilityReductionSlider().getInputDefWithDescriptions());
        out.add(new DashboardSmartChargingCheckbox().getInputDefWithDescriptions());
        for (String id : VehicleScenario.companySliderIds()) {
            out.add(
                    new InputDef(
                            id,
                            CompanyInputs.VEHICLE_LABELS.get(id).dutch(),
                            CompanyInputs.VEHICLE_LABELS.get(id).english(),
                            "mobility",
                            0,
                            0,
                            1,
                            0,
                            "voertuigen",
                            InputType.SLIDER,
                            (m, gcs) -> VehicleScenario.companySlider(m, getSingle(gcs), id).value(),
                            (m, v, gcs) -> applyVehicleSlider(m, getSingle(gcs), id, v),
                            (m, gcs) -> {
                                VehicleScenario.VehicleSlider slider = VehicleScenario.companySlider(m, getSingle(gcs), id);
                                return new double[] {slider.min(), slider.max()};
                            }
                    )
            );
        }
        return out;
    }

    /**
     * The prices a company can have of its own for its energy. Per carrier a choice between the standard price
     * and an own price, with the own price behind it.
     */
    protected List<InputDef> tariffInputs() {
        return List.of(
                new CompanyElectricityTariffRadioButton().getInputDefWithDescriptions(),
                new CompanyElectricityDeliveryPriceSlider().getInputDefWithDescriptions(),
                new CompanyElectricityFeedinPriceSlider().getInputDefWithDescriptions(),
                new CompanyMethaneTariffRadioButton().getInputDefWithDescriptions(),
                new CompanyMethanePriceSlider().getInputDefWithDescriptions(),
                new CompanyHeatTariffRadioButton().getInputDefWithDescriptions(),
                new CompanyHeatPriceSlider().getInputDefWithDescriptions(),
                new CompanyHydrogenTariffRadioButton().getInputDefWithDescriptions(),
                new CompanyHydrogenPriceSlider().getInputDefWithDescriptions(),
                new CompanyPetroleumFuelTariffRadioButton().getInputDefWithDescriptions(),
                new CompanyPetroleumFuelPriceSlider().getInputDefWithDescriptions()
        );
    }

    /**
     * One of the nine vehicle sliders, driven to an absolute target through the source's own setter.
     *
     * <p>An apply the replacement loops could not finish is REPORTED, not swallowed: {@code applyCompanySlider}
     * returns false when its guard tripped, and a silent false would leave the connection half-converted while
     * the response claimed success.
     */
    private static void applyVehicleSlider(EnergyModel em, GridConnection gc, String id, double value) {
        if (!VehicleScenario.applyCompanySlider(em, gc, id, (int) Math.round(value))) {
            throw new IllegalStateException(
                    id
                    + ": de vervangings-loops konden deze wijziging niet afmaken "
                    + "(de tellers van deze aansluiting en haar voertuiglijsten spreken elkaar tegen). "
                    + "Er is niets stilzwijgend half toegepast — zie de engine-log, regel 'VEHICLE SLIDER GUARD'."
            );
        }
    }
}
