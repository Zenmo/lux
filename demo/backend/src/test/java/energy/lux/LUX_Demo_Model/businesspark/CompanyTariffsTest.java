package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CompanyControl;
import energy.lux.dto.CompanyResponse;
import energy.lux.dto.EnergyCostAmounts;
import energy.lux.dto.EnergyCostCarrier;
import energy.lux.dto.EnergyCostVat;
import energy.lux.dto.EnergyCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.CompanyMapper;
import energy.lux.uiservices.charts.EnergyCostsChart;
import energy.lux.uiservices.engineinterfaces.economic.CompanyTariffUtil;
import energy.lux.uiservices.inputs.CompanyInputs;
import energy.lux.uiservices.inputs.CompanyInputsFactory;
import energy.lux.uiservices.scenarios.SerializedScenario;
import energy.lux.uiservices.serialization.SerializerUtil;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The prices a company can have of its own for its energy, on the real business park: the controls of the
 * company screen, what they do to the energy costs of that company, and whether they survive saving and
 * loading a scenario.
 */
public class CompanyTariffsTest {

    private static final double ROUNDING = 1e-9;
    private static final CompanyInputs INPUTS = new CompanyInputsFactory().create();

    private static EnergyModel energyModel;
    /** A company that takes electricity and gas from the grid. */
    private static GCUtility company;

    @BeforeAll
    static void loadBusinessparkAndRunTheYear() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.f_runRapidSimulation();
        for (GCUtility candidate : energyModel.UtilityConnections) {
            if (candidate.v_isActive
                    && candidate.p_owner != null
                    && taken_kWh(candidate.getRapidRunData(), OL_EnergyCarriers.ELECTRICITY) > 0
                    && taken_kWh(candidate.getRapidRunData(), OL_EnergyCarriers.METHANE) > 0) {
                company = candidate;
                break;
            }
        }
        assertNotNull(company, "the demo needs a company that takes electricity and gas");
    }

    @AfterEach
    void backToTheStandardPrices() {
        ConnectionOwner owner = company.p_owner;
        owner.p_ownElectricityDeliveryPrice_eurpkWh = null;
        owner.p_ownElectricityFeedinPrice_eurpkWh = null;
        owner.p_ownMethanePrice_eurpkWh = null;
        owner.p_ownHeatPrice_eurpkWh = null;
        owner.p_ownHydrogenPrice_eurpkWh = null;
        owner.p_ownPetroleumFuelPrice_eurpkWh = null;
    }

    @Test
    void theScreenOffersAPriceChoiceForEveryCarrierTheCompanyUses() {
        CompanyResponse document = document();
        List<String> ids = tariffIds(document);

        assertTrue(ids.contains("rb_electricityTariffCompany"));
        assertTrue(ids.contains("rb_methaneTariffCompany"));
        assertFalse(CompanyTariffUtil.usesCarrier(company, OL_EnergyCarriers.HYDROGEN), "the company uses no hydrogen");
        assertFalse(ids.contains("rb_hydrogenTariffCompany"), "so it gets no choice for the price of hydrogen");
        // The price itself only shows once the company has one of its own.
        assertFalse(ids.contains("sl_electricityDeliveryPriceCompany"));
        assertFalse(ids.contains("sl_methanePriceCompany"));
        for (CompanyControl control : document.getTariffs()) {
            assertNumber(0.0, control.getValue(), control.getId() + " starts on the standard price");
            assertNotNull(control.getInfoDutch(), control.getId() + " has an info text");
            assertNotNull(control.getInfoEnglish(), control.getId() + " has an info text");
        }
        // The prices stand next to the controls of the original screen, outside their count.
        assertEquals(document.getCoverage().getTotal(), document.getCoverage().getEmitted());
    }

    @Test
    void aFixedElectricityPriceStartsAtTheAverageMarketPriceAndCanBeChanged() {
        ConnectionOwner owner = company.p_owner;
        double average_eurpkWh = CompanyTariffUtil.standardPrice_eurpkWh(energyModel, OL_EnergyCarriers.ELECTRICITY);
        assertTrue(average_eurpkWh > 0, "the market has a price");

        apply("rb_electricityTariffCompany", 1);

        assertEquals(average_eurpkWh, owner.p_ownElectricityDeliveryPrice_eurpkWh, 0.0005);
        assertEquals(owner.p_ownElectricityDeliveryPrice_eurpkWh, owner.p_ownElectricityFeedinPrice_eurpkWh);
        assertNumber(1.0, tariff("rb_electricityTariffCompany").getValue(), "the fixed price is chosen");
        assertEquals(owner.p_ownElectricityDeliveryPrice_eurpkWh, tariff("sl_electricityDeliveryPriceCompany").getValue());
        assertEquals(owner.p_ownElectricityFeedinPrice_eurpkWh, tariff("sl_electricityFeedinPriceCompany").getValue());

        apply("sl_electricityDeliveryPriceCompany", 0.25);
        apply("sl_electricityFeedinPriceCompany", 0.04);

        assertNumber(0.25, owner.p_ownElectricityDeliveryPrice_eurpkWh, "price of what is taken");
        assertNumber(0.04, owner.p_ownElectricityFeedinPrice_eurpkWh, "price of what is fed back in");
        assertNumber(0.25, tariff("sl_electricityDeliveryPriceCompany").getValue(), "the screen shows the new price");

        // Back to the market price: both prices are gone, and so are their controls.
        apply("rb_electricityTariffCompany", 0);

        assertNull(owner.p_ownElectricityDeliveryPrice_eurpkWh);
        assertNull(owner.p_ownElectricityFeedinPrice_eurpkWh);
        assertFalse(tariffIds(document()).contains("sl_electricityDeliveryPriceCompany"));
    }

    @Test
    void theGasPriceIsEnteredPerCubicMetre() {
        ConnectionOwner owner = company.p_owner;
        double standard_eurpkWh = energyModel.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.METHANE);
        double kWhPerCubicMetre = energyModel.avgc_data.gas_kWhpm3();

        apply("rb_methaneTariffCompany", 1);

        assertNumber(standard_eurpkWh, owner.p_ownMethanePrice_eurpkWh, "an own price starts at the standard price");
        assertEquals(standard_eurpkWh * kWhPerCubicMetre, tariff("sl_methanePriceCompany").getValue(), standard_eurpkWh * kWhPerCubicMetre * ROUNDING);
        assertEquals("€/m3", tariff("sl_methanePriceCompany").getUnit());

        apply("sl_methanePriceCompany", 1.20);

        assertEquals(1.20 / kWhPerCubicMetre, owner.p_ownMethanePrice_eurpkWh, ROUNDING);
        assertEquals(1.20, tariff("sl_methanePriceCompany").getValue(), ROUNDING);
    }

    @Test
    void aPriceBelowZeroIsRefused() {
        apply("rb_methaneTariffCompany", 1);
        double before_eurpkWh = company.p_owner.p_ownMethanePrice_eurpkWh;

        assertThrows(IllegalArgumentException.class, () -> INPUTS.applyValue(energyModel, "sl_methanePriceCompany", -0.5, company));

        assertNumber(before_eurpkWh, company.p_owner.p_ownMethanePrice_eurpkWh, "the price that was there stays");
    }

    /** What is taken costs the fixed price plus energy tax; what is fed back in earns its own fixed price. */
    @Test
    void aFixedElectricityPriceIsPaidForEveryKilowattHour() {
        J_RapidRunData results = company.getRapidRunData();
        EnergyCosts standard = EnergyCostsChart.of(energyModel, results, null, null);
        // Without prices of its own the company pays the standard prices.
        assertSameCosts(standard, EnergyCostsChart.of(energyModel, results, null, company.p_owner));

        CompanyTariffUtil.setOwnPrice_eurpkWh(company, OL_EnergyCarriers.ELECTRICITY, 0.20);
        CompanyTariffUtil.setOwnElectricityFeedinPrice_eurpkWh(company, 0.05);
        EnergyCosts own = EnergyCostsChart.of(energyModel, results, null, company.p_owner);

        double taken_kWh = taken_kWh(results, OL_EnergyCarriers.ELECTRICITY);
        double fedIn_kWh = fedIn_kWh(results, OL_EnergyCarriers.ELECTRICITY);
        double tax_eurpkWh = energyModel.avgc_data.economicAVGC().getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, taken_kWh);
        EnergyCostAmounts electricity = carrierOf(own, "ELECTRICITY");
        assertClose((0.20 + tax_eurpkWh) * taken_kWh, electricity.getImportCosts().getScenario_eur(), "costs of what is taken");
        assertClose(0.05 * fedIn_kWh, electricity.getExportRevenue().getScenario_eur(), "revenue of what is fed back in");
        // The other carriers keep their standard price.
        assertSameAmounts(carrierOf(standard, "METHANE"), carrierOf(own, "METHANE"), "gas");
    }

    @Test
    void anOwnGasPriceReplacesTheStandardPrice() {
        J_RapidRunData results = company.getRapidRunData();
        J_AVGC_Economic_data economicData = energyModel.avgc_data.economicAVGC();
        double own_eurpkWh = 2 * economicData.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.METHANE);

        CompanyTariffUtil.setOwnPrice_eurpkWh(company, OL_EnergyCarriers.METHANE, own_eurpkWh);
        EnergyCosts own = EnergyCostsChart.of(energyModel, results, null, company.p_owner);

        double taken_kWh = taken_kWh(results, OL_EnergyCarriers.METHANE);
        double tax_eurpkWh = economicData.getEnergyTaxesECImport_eurpkWh(OL_EnergyCarriers.METHANE, taken_kWh);
        assertClose((own_eurpkWh + tax_eurpkWh) * taken_kWh, carrierOf(own, "METHANE").getImportCosts().getScenario_eur(), "gas costs");
        assertSameAmounts(
                carrierOf(EnergyCostsChart.of(energyModel, results, null, null), "ELECTRICITY"),
                carrierOf(own, "ELECTRICITY"),
                "electricity keeps the market price"
        );
    }

    @Test
    void ownPricesSurviveSavingAndLoadingAScenario() {
        CompanyTariffUtil.setOwnPrice_eurpkWh(company, OL_EnergyCarriers.ELECTRICITY, 0.21);
        CompanyTariffUtil.setOwnElectricityFeedinPrice_eurpkWh(company, 0.06);
        CompanyTariffUtil.setOwnPrice_eurpkWh(company, OL_EnergyCarriers.METHANE, 0.11);

        EnergyModel loaded = new SerializedScenario("t", "t", "t", "t", SerializerUtil.serialize(energyModel)).applyScenario(energyModel);

        GridConnection sameCompany = loaded.c_gridConnections.stream()
                .filter(gridConnection -> gridConnection.p_gridConnectionID.equals(company.p_gridConnectionID))
                .findFirst()
                .orElseThrow();
        assertNumber(0.21, sameCompany.p_owner.p_ownElectricityDeliveryPrice_eurpkWh, "price of what is taken");
        assertNumber(0.06, sameCompany.p_owner.p_ownElectricityFeedinPrice_eurpkWh, "price of what is fed back in");
        assertNumber(0.11, sameCompany.p_owner.p_ownMethanePrice_eurpkWh, "gas price");
        // A price that was not set stays empty.
        assertNull(sameCompany.p_owner.p_ownHeatPrice_eurpkWh);
    }

    private static void apply(String id, double value) {
        assertTrue(INPUTS.applyValue(energyModel, id, value, company), id + " is a control of the company screen");
    }

    private static CompanyResponse document() {
        return CompanyMapper.INSTANCE.toResponse(INPUTS, energyModel, company);
    }

    private static List<String> tariffIds(CompanyResponse document) {
        return document.getTariffs().stream().map(CompanyControl::getId).toList();
    }

    private static CompanyControl tariff(String id) {
        return document().getTariffs().stream()
                .filter(control -> control.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the screen has no " + id));
    }

    private static double taken_kWh(J_RapidRunData results, OL_EnergyCarriers carrier) {
        return energy_kWh(results, carrier, true);
    }

    private static double fedIn_kWh(J_RapidRunData results, OL_EnergyCarriers carrier) {
        return energy_kWh(results, carrier, false);
    }

    private static double energy_kWh(J_RapidRunData results, OL_EnergyCarriers carrier, boolean taken) {
        if (results == null || results.am_totalBalanceAccumulators_kW.get(carrier) == null) {
            return 0;
        }
        double[] balance_kW = results.am_totalBalanceAccumulators_kW.get(carrier).getTimeSeries_kW();
        double timeStep_h = results.am_totalBalanceAccumulators_kW.get(carrier).getSignalResolution_h();
        double energy_kWh = 0;
        for (double balance : balance_kW) {
            energy_kWh += (taken ? Math.max(0, balance) : Math.max(0, -balance)) * timeStep_h;
        }
        return energy_kWh;
    }

    private static EnergyCostAmounts carrierOf(EnergyCosts chart, String carrier) {
        return Arrays.stream(chart.variant(EnergyCostVat.EXCLUDING_VAT).getCarriers())
                .filter(candidate -> carrier.equals(candidate.getCarrier()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + carrier))
                .getAmounts();
    }

    /** The same carriers with the same amounts. The amounts hold arrays, so they are compared one by one. */
    private static void assertSameCosts(EnergyCosts expected, EnergyCosts actual) {
        assertEquals(expected.getVat_fr(), actual.getVat_fr(), 0.0);
        assertEquals(expected.getCarriers().length, actual.getCarriers().length);
        for (EnergyCostCarrier carrier : expected.getCarriers()) {
            assertSameAmounts(carrier.getAmounts(), carrierOf(actual, carrier.getCarrier()), carrier.getCarrier());
        }
    }

    private static void assertSameAmounts(EnergyCostAmounts expected, EnergyCostAmounts actual, String what) {
        assertArrayEquals(expected.getMonthlyImportCosts_eur(), actual.getMonthlyImportCosts_eur(), what + ": costs");
        assertArrayEquals(expected.getMonthlyExportRevenue_eur(), actual.getMonthlyExportRevenue_eur(), what + ": revenue");
        assertEquals(expected.getCurrentSituationImportCosts_eur(), actual.getCurrentSituationImportCosts_eur(), what);
        assertEquals(expected.getCurrentSituationExportRevenue_eur(), actual.getCurrentSituationExportRevenue_eur(), what);
    }

    private static void assertNumber(double expected, Double actual, String what) {
        assertNotNull(actual, what);
        assertEquals(expected, actual.doubleValue(), 0.0, what);
    }

    private static void assertClose(double expected, double actual, String what) {
        assertEquals(expected, actual, Math.abs(expected) * ROUNDING, what);
    }
}
