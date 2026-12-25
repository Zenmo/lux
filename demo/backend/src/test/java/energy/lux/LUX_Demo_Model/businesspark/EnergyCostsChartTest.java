package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ComparedAmount;
import energy.lux.dto.CostRun;
import energy.lux.dto.CurrentSituation;
import energy.lux.dto.EnergyCostAmounts;
import energy.lux.dto.EnergyCostCarrier;
import energy.lux.dto.EnergyCostVariant;
import energy.lux.dto.EnergyCostVat;
import energy.lux.dto.EnergyCosts;
import energy.lux.dto.ModelCostsDto;
import energy.lux.dto.TotalCostsOverTime;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.AverageGCEconomicData;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.ResultsBuilder;
import energy.lux.uiservices.CustomCoop;
import energy.lux.uiservices.charts.EnergyCostsChart;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.CompanyInputsFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import kotlin.Pair;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the energy costs chart, on the real business park. What the service sends is checked against
 * the model, and what the shared type works out from it is checked too.
 *
 * <p>The year runs twice. The first run is the current situation. Then one company gets more solar panels
 * and the year runs again, so its scenario differs from its current situation.
 */
public class EnergyCostsChartTest {

    private static final double ROUNDING = 1e-9;
    private static final List<String> CARRIER_ORDER =
            List.of("ELECTRICITY", "METHANE", "PETROLEUM_FUEL", "HEAT", "HYDROGEN", "IRON_POWDER");

    private static EnergyModel energyModel;
    /** A company that delivered its own data, so the model keeps its current situation. It got more solar panels. */
    private static GCUtility changedCompany;

    @BeforeAll
    static void loadBusinessparkAndRunTheYearTwice() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.runRapidSimulation();

        for (GCUtility company : energyModel.UtilityConnections) {
            if (company.v_isActive && company.p_owner != null && company.p_owner.p_detailedCompany && company.p_roofSurfaceArea_m2 > 0) {
                changedCompany = company;
                break;
            }
        }
        assertNotNull(changedCompany, "the demo needs a company with own data and a roof");
        double installed_kWp = CompanyPVUtil.companyPV_kWp(changedCompany);
        assertTrue(new CompanyInputsFactory().create().applyValue(energyModel, "sl_rooftopPVCompany", installed_kWp + 500, changedCompany));
        energyModel.runRapidSimulation();
    }

    @Test
    void theAreaListsItsCarriersInAFixedOrderWithTwelveMonthsEach() {
        EnergyCosts chart = EnergyCostsChart.of(energyModel, energyModel.getRapidRunData(), null);

        List<String> carriers = Arrays.stream(chart.getCarriers()).map(EnergyCostCarrier::getCarrier).toList();
        assertTrue(carriers.contains("ELECTRICITY") && carriers.contains("METHANE"), "the area uses electricity and gas");
        List<String> inFixedOrder = CARRIER_ORDER.stream().filter(carriers::contains).toList();
        assertEquals(inFixedOrder, carriers);
        for (EnergyCostCarrier carrier : chart.getCarriers()) {
            assertEquals(12, carrier.getAmounts().getMonthlyImportCosts_eur().length);
            assertEquals(12, carrier.getAmounts().getMonthlyExportRevenue_eur().length);
        }
        for (EnergyCostVat vat : EnergyCostVat.values()) {
            assertEquals(vat, chart.variant(vat).getVat());
            assertEquals(carriers.size(), chart.variant(vat).getCarriers().length);
        }
    }

    @Test
    void monthsYearsAndCarriersAddUpForTheAreaAndForEveryConnection() {
        assertAddsUp("area", EnergyCostsChart.of(energyModel, energyModel.getRapidRunData(), null));
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.getRapidRunData() == null) continue;
            assertAddsUp(
                    gridConnection.p_gridConnectionID,
                    EnergyCostsChart.of(energyModel, gridConnection.getRapidRunData(), gridConnection.v_originalRapidRunData)
            );
        }
    }

    /** VAT is counted on what is taken from the grid, not on what is fed back in. */
    @Test
    void withVatTheCostsAreHigherByTheVatAndTheRevenueIsTheSame() {
        EnergyCosts chart = EnergyCostsChart.of(energyModel, energyModel.getRapidRunData(), null);
        double vat_fr = energyModel.avgc_data.economicAVGC().getValueAddedTaxEnergy_fr();
        assertEquals(vat_fr, chart.getVat_fr(), 0.0);

        EnergyCostAmounts without = chart.variant(EnergyCostVat.EXCLUDING_VAT).getAllCarriers();
        EnergyCostAmounts with = chart.variant(EnergyCostVat.INCLUDING_VAT).getAllCarriers();
        assertTrue(without.getImportCosts().getScenario_eur() > 0, "the area takes energy from the grid");
        assertTrue(without.getExportRevenue().getScenario_eur() > 0, "the area feeds energy back in");
        assertEquals(
                without.getImportCosts().getScenario_eur() * (1 + vat_fr),
                with.getImportCosts().getScenario_eur(),
                with.getImportCosts().getScenario_eur() * ROUNDING
        );
        assertEquals(without.getExportRevenue().getScenario_eur(), with.getExportRevenue().getScenario_eur(), 0.0);
    }

    /** A carrier with a fixed price: every kWh taken costs that price plus the energy tax. */
    @Test
    void gasCostsItsPricePlusEnergyTaxForEveryKilowattHourTaken() {
        RapidRunData area = energyModel.getRapidRunData();
        double[] balance_kW = area.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.METHANE).getTimeSeries_kW();
        double timeStep_h = area.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.METHANE).getSignalResolution_h();
        double taken_kWh = 0.0;
        for (double balance : balance_kW) {
            taken_kWh += Math.max(0.0, balance) * timeStep_h;
        }
        AverageGCEconomicData economicData = energyModel.avgc_data.economicAVGC();
        double price_eurpkWh = economicData.getAverageCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.METHANE);
        double tax_eurpkWh = economicData.getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.METHANE, taken_kWh);

        EnergyCosts chart = EnergyCostsChart.of(energyModel, area, null);
        double costs_eur = carrierOf(chart.variant(EnergyCostVat.EXCLUDING_VAT), "METHANE").getImportCosts().getScenario_eur();

        assertTrue(taken_kWh > 0, "the area takes gas from the grid");
        assertEquals((price_eurpkWh + tax_eurpkWh) * taken_kWh, costs_eur, costs_eur * ROUNDING);
    }

    /** Electricity is priced per moment: what is taken costs the price of that moment plus energy tax. */
    @Test
    void electricityFollowsThePriceOfEachMoment() {
        RapidRunData area = energyModel.getRapidRunData();
        double[] balance_kW = area.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW();
        double timeStep_h = area.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getSignalResolution_h();
        double runStartTime_h = energyModel.p_timeParameters.getRunStartTime_h();
        double taken_kWh = 0.0;
        for (double balance : balance_kW) {
            taken_kWh += Math.max(0.0, balance) * timeStep_h;
        }
        double tax_eurpkWh = energyModel.avgc_data.economicAVGC().getEnergyTaxesEnergyCarrierImport_eurpkWh(OL_EnergyCarriers.ELECTRICITY, taken_kWh);
        double expectedCosts_eur = 0.0;
        double expectedRevenue_eur = 0.0;
        for (int step = 0; step < balance_kW.length; step++) {
            double price_eurpkWh =
                    energyModel.pp_dayAheadElectricityPricing_eurpMWh.getValue((step * timeStep_h + runStartTime_h) % 8760) / 1000.0;
            if (balance_kW[step] > 0) {
                expectedCosts_eur += (price_eurpkWh + tax_eurpkWh) * balance_kW[step] * timeStep_h;
            } else {
                expectedRevenue_eur += price_eurpkWh * -balance_kW[step] * timeStep_h;
            }
        }

        EnergyCosts chart = EnergyCostsChart.of(energyModel, area, null);
        EnergyCostAmounts electricity = carrierOf(chart.variant(EnergyCostVat.EXCLUDING_VAT), "ELECTRICITY");

        assertEquals(expectedCosts_eur, electricity.getImportCosts().getScenario_eur(), Math.abs(expectedCosts_eur) * ROUNDING);
        assertEquals(expectedRevenue_eur, electricity.getExportRevenue().getScenario_eur(), Math.abs(expectedRevenue_eur) * ROUNDING);
    }

    @Test
    void withoutACurrentSituationOnlyTheScenarioIsGiven() {
        EnergyCosts chart = EnergyCostsChart.of(energyModel, energyModel.getRapidRunData(), null);

        for (EnergyCostVat vat : EnergyCostVat.values()) {
            for (ComparedAmount amount : amountsOf(chart.variant(vat).getAllCarriers())) {
                assertNotNull(amount.getScenario_eur());
                assertNull(amount.getCurrentSituation_eur());
                assertNull(amount.getChange_eur());
                assertNull(amount.getChangeIsFavourable());
            }
        }
    }

    /** More solar panels: the company takes less from the grid and feeds more back in. Both are good for it. */
    @Test
    void theCompanyWithMoreSolarPanelsIsComparedWithItsCurrentSituation() {
        RapidRunData scenario = changedCompany.getRapidRunData();
        RapidRunData currentSituation = changedCompany.v_originalRapidRunData;
        assertNotNull(currentSituation, "the company delivered own data, so there is a current situation");
        assertFalse(scenario == currentSituation, "the second run made new results");

        EnergyCosts chart = EnergyCostsChart.of(energyModel, scenario, currentSituation);
        EnergyCosts ofCurrentSituation = EnergyCostsChart.of(energyModel, currentSituation, null);

        for (EnergyCostVat vat : EnergyCostVat.values()) {
            EnergyCostAmounts compared = chart.variant(vat).getAllCarriers();
            EnergyCostAmounts current = ofCurrentSituation.variant(vat).getAllCarriers();
            assertCompared(compared.getImportCosts(), current.getImportCosts().getScenario_eur(), false);
            assertCompared(compared.getExportRevenue(), current.getExportRevenue().getScenario_eur(), true);
            assertCompared(compared.getNetCosts(), current.getNetCosts().getScenario_eur(), false);

            assertTrue(compared.getImportCosts().getChange_eur() < 0, "less is taken from the grid");
            assertEquals(Boolean.TRUE, compared.getImportCosts().getChangeIsFavourable());
            assertTrue(compared.getExportRevenue().getChange_eur() > 0, "more is fed back in");
            assertEquals(Boolean.TRUE, compared.getExportRevenue().getChangeIsFavourable());
            assertEquals(Boolean.TRUE, compared.getNetCosts().getChangeIsFavourable());
        }
    }

    @Test
    void theAreaIsTheChartsOfItsConnectionsAddedUp() {
        EnergyCosts chart = EnergyCostsChart.ofConnections(energyModel, energyModel.c_gridConnections, false);
        List<EnergyCosts> own = new ArrayList<>();
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.v_isActive && gridConnection.getRapidRunData() != null) {
                own.add(EnergyCostsChart.of(energyModel, gridConnection.getRapidRunData(), null));
            }
        }

        assertAddedUp(chart, own);
        assertSameEnergyCosts(chart, new ResultsBuilder().areaCostsDto(energyModel, energyModel.getRapidRunData()));
    }

    /**
     * Every connection buys and sells at the same price per moment, so the area's energy costs as much as when
     * it was bought as a whole. Only the energy tax is that of every connection on what it takes itself.
     */
    @Test
    void addedUpTheAreaPaysForItsEnergyAsAWholeAndEnergyTaxPerConnection() {
        RapidRunData area = energyModel.getRapidRunData();
        AverageGCEconomicData economicData = energyModel.avgc_data.economicAVGC();
        double runStartTime_h = energyModel.p_timeParameters.getRunStartTime_h();
        EnergyCostVariant chart = EnergyCostsChart.ofConnections(energyModel, energyModel.c_gridConnections, false).variant(EnergyCostVat.EXCLUDING_VAT);

        for (OL_EnergyCarriers carrier : List.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE)) {
            Accumulator balance = area.am_totalBalanceAccumulators_kW.get(carrier);
            double[] balance_kW = balance.getTimeSeries_kW();
            double timeStep_h = balance.getSignalResolution_h();
            double expected_eur = 0.0;
            for (int step = 0; step < balance_kW.length; step++) {
                double price_eurpkWh = carrier == OL_EnergyCarriers.ELECTRICITY
                        ? energyModel.pp_dayAheadElectricityPricing_eurpMWh.getValue((step * timeStep_h + runStartTime_h) % 8760) / 1000.0
                        : economicData.getAverageCostOfEnergyCarrier_eurpkWh(carrier);
                expected_eur += price_eurpkWh * balance_kW[step] * timeStep_h;
            }
            for (GridConnection gridConnection : energyModel.c_gridConnections) {
                RapidRunData results = gridConnection.getRapidRunData();
                if (!gridConnection.v_isActive || results == null || !results.activeEnergyCarriers.contains(carrier)
                        || results.am_totalBalanceAccumulators_kW.get(carrier) == null) {
                    continue;
                }
                double taken_kWh = taken_kWh(results, carrier);
                expected_eur += economicData.getEnergyTaxesEnergyCarrierImport_eurpkWh(carrier, taken_kWh) * taken_kWh;
            }

            EnergyCostAmounts amounts = carrierOf(chart, carrier.toString());
            assertEquals(expected_eur, amounts.getNetCosts().getScenario_eur(), amounts.getImportCosts().getScenario_eur() * 1e-6, carrier.toString());
        }
    }

    @Test
    void aGroupIsTheChartsOfItsMembersAddedUpAlsoInItsCurrentSituation() {
        List<GridConnection> members = new ArrayList<>();
        for (GCUtility company : energyModel.UtilityConnections) {
            if (company.v_isActive && company.p_owner != null && company.p_owner.p_detailedCompany && company.getRapidRunData() != null) {
                members.add(company);
            }
        }
        assertTrue(members.contains(changedCompany), "the company with more solar panels is in the group");
        EnergyCoop group = energyModel.addEnergyCoop(new ArrayList<>(members), energyModel.p_timeParameters, CustomCoop.ACTOR_ID);
        try {
            ResultsBuilder builder = new ResultsBuilder();
            Pair<CurrentSituation, RapidRunData> comparison = builder.currentSituationOf(group, members);
            assertEquals(CurrentSituation.COMPARED, comparison.getFirst());
            ModelCostsDto costs = builder.groupCostsDto(energyModel, group, members, comparison);

            List<EnergyCosts> own = new ArrayList<>();
            List<EnergyCosts> ownCurrentSituations = new ArrayList<>();
            for (GridConnection member : members) {
                own.add(EnergyCostsChart.of(energyModel, member.getRapidRunData(), null));
                ownCurrentSituations.add(EnergyCostsChart.of(energyModel, member.v_originalRapidRunData, null));
            }
            assertAddedUp(costs.getEnergy(), own);
            for (EnergyCostCarrier carrier : costs.getEnergy().variant(EnergyCostVat.EXCLUDING_VAT).getCarriers()) {
                double currentImport_eur = 0.0;
                double currentExport_eur = 0.0;
                for (EnergyCosts ownCurrentSituation : ownCurrentSituations) {
                    EnergyCostAmounts amounts = amountsOrNull(ownCurrentSituation.variant(EnergyCostVat.EXCLUDING_VAT), carrier.getCarrier());
                    if (amounts != null) {
                        currentImport_eur += amounts.getImportCosts().getScenario_eur();
                        currentExport_eur += amounts.getExportRevenue().getScenario_eur();
                    }
                }
                ComparedAmount importCosts = carrier.getAmounts().getImportCosts();
                ComparedAmount exportRevenue = carrier.getAmounts().getExportRevenue();
                assertEquals(currentImport_eur, importCosts.getCurrentSituation_eur(), Math.abs(currentImport_eur) * ROUNDING, carrier.getCarrier());
                assertEquals(currentExport_eur, exportRevenue.getCurrentSituation_eur(), Math.abs(currentExport_eur) * ROUNDING, carrier.getCarrier());
            }
            assertSameEnergyCosts(costs.getEnergy(), costs);
        } finally {
            energyModel.removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    /** The other way round: seen from the scenario, the current situation costs more. That is not good. */
    @Test
    void higherCostsAndLowerRevenueAreMarkedAsNotGood() {
        EnergyCosts chart = EnergyCostsChart.of(energyModel, changedCompany.v_originalRapidRunData, changedCompany.getRapidRunData());
        EnergyCostAmounts compared = chart.variant(EnergyCostVat.EXCLUDING_VAT).getAllCarriers();

        assertEquals(Boolean.FALSE, compared.getImportCosts().getChangeIsFavourable());
        assertEquals(Boolean.FALSE, compared.getExportRevenue().getChangeIsFavourable());
        assertEquals(Boolean.FALSE, compared.getNetCosts().getChangeIsFavourable());
    }

    /** Every carrier and every month of the chart is that of the other charts added up. */
    private static void assertAddedUp(EnergyCosts chart, List<EnergyCosts> charts) {
        EnergyCostVariant variant = chart.variant(EnergyCostVat.EXCLUDING_VAT);
        List<String> expectedCarriers = CARRIER_ORDER.stream()
                .filter(carrier -> charts.stream().anyMatch(own -> amountsOrNull(own.variant(EnergyCostVat.EXCLUDING_VAT), carrier) != null))
                .toList();
        assertEquals(expectedCarriers, Arrays.stream(variant.getCarriers()).map(EnergyCostCarrier::getCarrier).toList());
        for (EnergyCostCarrier carrier : variant.getCarriers()) {
            double[] import_eur = new double[12];
            double[] export_eur = new double[12];
            for (EnergyCosts own : charts) {
                EnergyCostAmounts amounts = amountsOrNull(own.variant(EnergyCostVat.EXCLUDING_VAT), carrier.getCarrier());
                if (amounts == null) {
                    continue;
                }
                for (int month = 0; month < 12; month++) {
                    import_eur[month] += amounts.getMonthlyImportCosts_eur()[month];
                    export_eur[month] += amounts.getMonthlyExportRevenue_eur()[month];
                }
            }
            for (int month = 0; month < 12; month++) {
                String where = carrier.getCarrier() + " month " + month;
                assertEquals(import_eur[month], carrier.getAmounts().getMonthlyImportCosts_eur()[month], Math.abs(import_eur[month]) * ROUNDING, where);
                assertEquals(export_eur[month], carrier.getAmounts().getMonthlyExportRevenue_eur()[month], Math.abs(export_eur[month]) * ROUNDING, where);
            }
        }
    }

    /** The results builder gives this chart, and the same energy costs in the costs over time. */
    private static void assertSameEnergyCosts(EnergyCosts chart, ModelCostsDto costs) {
        double net_eur = chart.variant(EnergyCostVat.EXCLUDING_VAT).getAllCarriers().getNetCosts().getScenario_eur();
        assertEquals(net_eur, costs.getEnergy().variant(EnergyCostVat.EXCLUDING_VAT).getAllCarriers().getNetCosts().getScenario_eur(), Math.abs(net_eur) * ROUNDING);
        TotalCostsOverTime current = Arrays.stream(costs.getTotalOverTime())
                .filter(run -> run.getRun() == CostRun.CURRENT)
                .findFirst()
                .orElseThrow();
        assertEquals(net_eur, current.getEnergy_eurpyr(), Math.abs(net_eur) * ROUNDING);
    }

    private static double taken_kWh(RapidRunData results, OL_EnergyCarriers carrier) {
        Accumulator balance = results.am_totalBalanceAccumulators_kW.get(carrier);
        double taken_kWh = 0.0;
        for (double balance_kW : balance.getTimeSeries_kW()) {
            taken_kWh += Math.max(0.0, balance_kW) * balance.getSignalResolution_h();
        }
        return taken_kWh;
    }

    private static void assertCompared(ComparedAmount amount, double currentSituation_eur, boolean higherIsBetter) {
        assertEquals(currentSituation_eur, amount.getCurrentSituation_eur(), Math.abs(currentSituation_eur) * ROUNDING);
        double change_eur = amount.getScenario_eur() - currentSituation_eur;
        assertEquals(change_eur, amount.getChange_eur(), Math.abs(currentSituation_eur) * ROUNDING);
        if (change_eur != 0.0) {
            assertEquals((change_eur > 0) == higherIsBetter, amount.getChangeIsFavourable());
        }
    }

    private static void assertAddsUp(String scope, EnergyCosts chart) {
        for (EnergyCostVat vat : EnergyCostVat.values()) {
            EnergyCostVariant variant = chart.variant(vat);
            String where = scope + " " + vat;
            double[] importOfCarriers_eur = new double[12];
            double[] exportOfCarriers_eur = new double[12];
            for (EnergyCostCarrier carrier : variant.getCarriers()) {
                assertYearIsSumOfMonths(where + " " + carrier.getCarrier(), carrier.getAmounts());
                for (int month = 0; month < 12; month++) {
                    importOfCarriers_eur[month] += carrier.getAmounts().getMonthlyImportCosts_eur()[month];
                    exportOfCarriers_eur[month] += carrier.getAmounts().getMonthlyExportRevenue_eur()[month];
                }
            }
            EnergyCostAmounts all = variant.getAllCarriers();
            assertYearIsSumOfMonths(where + " all carriers", all);
            for (int month = 0; month < 12; month++) {
                assertEquals(importOfCarriers_eur[month], all.getMonthlyImportCosts_eur()[month],
                        Math.abs(importOfCarriers_eur[month]) * ROUNDING, where + ": costs of month " + month);
                assertEquals(exportOfCarriers_eur[month], all.getMonthlyExportRevenue_eur()[month],
                        Math.abs(exportOfCarriers_eur[month]) * ROUNDING, where + ": revenue of month " + month);
            }
        }
    }

    private static void assertYearIsSumOfMonths(String where, EnergyCostAmounts amounts) {
        double import_eur = 0.0;
        double export_eur = 0.0;
        double net_eur = 0.0;
        for (int month = 0; month < 12; month++) {
            double monthImport_eur = amounts.getMonthlyImportCosts_eur()[month];
            double monthExport_eur = amounts.getMonthlyExportRevenue_eur()[month];
            assertEquals(monthImport_eur - monthExport_eur, amounts.getMonthlyNetCosts_eur()[month],
                    (Math.abs(monthImport_eur) + Math.abs(monthExport_eur)) * ROUNDING, where + ": net of month " + month);
            import_eur += monthImport_eur;
            export_eur += monthExport_eur;
            net_eur += amounts.getMonthlyNetCosts_eur()[month];
        }
        assertEquals(import_eur, amounts.getImportCosts().getScenario_eur(), Math.abs(import_eur) * ROUNDING, where + ": costs of the year");
        assertEquals(export_eur, amounts.getExportRevenue().getScenario_eur(), Math.abs(export_eur) * ROUNDING, where + ": revenue of the year");
        assertEquals(net_eur, amounts.getNetCosts().getScenario_eur(), (Math.abs(import_eur) + Math.abs(export_eur)) * ROUNDING, where + ": net of the year");
    }

    private static List<ComparedAmount> amountsOf(EnergyCostAmounts amounts) {
        return List.of(amounts.getImportCosts(), amounts.getExportRevenue(), amounts.getNetCosts());
    }

    private static EnergyCostAmounts amountsOrNull(EnergyCostVariant variant, String carrier) {
        return Arrays.stream(variant.getCarriers())
                .filter(candidate -> carrier.equals(candidate.getCarrier()))
                .findFirst()
                .map(EnergyCostCarrier::getAmounts)
                .orElse(null);
    }

    private static EnergyCostAmounts carrierOf(EnergyCostVariant variant, String carrier) {
        return Arrays.stream(variant.getCarriers())
                .filter(candidate -> carrier.equals(candidate.getCarrier()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + carrier))
                .getAmounts();
    }
}
