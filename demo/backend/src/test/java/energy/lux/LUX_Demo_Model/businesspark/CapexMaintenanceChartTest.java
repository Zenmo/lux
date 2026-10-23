package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CapexMaintenance;
import energy.lux.dto.CapexMaintenanceAmounts;
import energy.lux.dto.CapexMaintenanceAsset;
import energy.lux.dto.CapexMaintenanceAssetType;
import energy.lux.dto.CapexMaintenancePayback;
import energy.lux.dto.CurrentSituation;
import energy.lux.dto.EnergyCostVat;
import energy.lux.dto.EnergyCosts;
import energy.lux.dto.ModelCostsDto;
import energy.lux.dto.TotalCosts;
import energy.lux.dto.TotalCostsDto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.mapper.ResultsBuilder;
import energy.lux.uiservices.charts.CapexMaintenanceChart;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.CompanyInputsFactory;

import java.util.Arrays;
import java.util.List;
import kotlin.Pair;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the CAPEX and maintenance chart, on the real business park. What the service sends is checked against
 * the model, and what the shared type works out from it for the ticked asset types is checked too.
 *
 * <p>The year runs twice. The first run is the current situation. Then one company gets more solar panels
 * and the year runs again, so its scenario differs from its current situation.
 */
public class CapexMaintenanceChartTest {

    private static final double ROUNDING = 1e-9;
    private static final CapexMaintenanceAssetType[] ALL_ASSETS = CapexMaintenanceAssetType.values();
    private static final int YEARS_OF_ALL_ASSETS = 20;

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
        energyModel.f_runRapidSimulation();

        for (GCUtility company : energyModel.UtilityConnections) {
            if (company.v_isActive && company.p_owner != null && company.p_owner.p_detailedCompany && company.p_roofSurfaceArea_m2 > 0) {
                changedCompany = company;
                break;
            }
        }
        assertNotNull(changedCompany, "the demo needs a company with own data and a roof");
        double installed_kWp = CompanyPVUtil.companyPV_kWp(changedCompany);
        assertTrue(new CompanyInputsFactory().create().applyValue(energyModel, "sl_rooftopPVCompany", installed_kWp + 500, changedCompany));
        energyModel.f_runRapidSimulation();
    }

    /** The investment is a price per kW plus a price per asset. The running costs follow the same two parts. */
    @Test
    void everyAssetTypeOfTheAreaGivesWhatItCostsToBuyAndToKeepRunning() {
        J_RapidRunData area = energyModel.getRapidRunData();
        J_AVGC_Economic_data economicData = energyModel.avgc_data.economicAVGC();
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, area, null);

        assertTrue(chart.getAssets().length >= 2, "the area has solar panels and more");
        List<CapexMaintenanceAssetType> inFixedOrder = Arrays.stream(CapexMaintenanceAssetType.values())
                .filter(asset -> Arrays.stream(chart.getAssets()).anyMatch(served -> served.getAsset() == asset))
                .toList();
        assertEquals(inFixedOrder, Arrays.stream(chart.getAssets()).map(CapexMaintenanceAsset::getAsset).toList());
        for (CapexMaintenanceAsset asset : chart.getAssets()) {
            String where = asset.getAsset().toString();
            OL_EnergyAssetType assetType = OL_EnergyAssetType.valueOf(asset.getAsset().name());
            assertTrue(area.assetsMetaData.getActiveAssets().contains(assetType), where);
            double count = area.assetsMetaData.getNumberOfActiveAssets(assetType);
            double capacity_kW = area.assetsMetaData.getActiveAssetCapacity_kW(assetType);
            double lifetime_yr = economicData.getAvgAssetLifeTime_yr(assetType);
            double investment_eur = count <= 0.0 ? 0.0 : capacity_kW * economicData.getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                    + count * economicData.getAvgAssetBaseCAPEX_eur(assetType);
            double maintenance_eurpyr = count <= 0.0 ? 0.0 : capacity_kW * economicData.getAvgAssetSizeDependentMaintenance_eurpkWpyr(assetType)
                    + count * economicData.getAvgAssetBaseMaintenance_eurpyr(assetType);
            CapexMaintenanceAmounts amounts = asset.getAmounts();

            assertEquals(count, asset.getCount(), 0.0, where);
            assertEquals(lifetime_yr, amounts.getLifetime_yr(), 0.0, where);
            assertEquals(investment_eur, amounts.getInvestment().getScenario_eur(), investment_eur * ROUNDING, where);
            assertEquals(maintenance_eurpyr, amounts.getMaintenancePerYear().getScenario_eur(), maintenance_eurpyr * ROUNDING, where);
            assertClose(investment_eur / lifetime_yr + maintenance_eurpyr, amounts.getCostsPerYear_eurpyr(), where + ": costs per year");
            assertClose(investment_eur + maintenance_eurpyr * lifetime_yr, amounts.getCostsOverLifetime_eur(), where + ": costs over the lifetime");
            assertYears(where, amounts, (int) Math.ceil(lifetime_yr), investment_eur, maintenance_eurpyr);
        }
    }

    @Test
    void theTickedAssetTypesAreAddedUpOverTwentyYears() {
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, energyModel.getRapidRunData(), null);
        double investment_eur = 0.0;
        double maintenance_eurpyr = 0.0;
        double costsPerYear_eurpyr = 0.0;
        for (CapexMaintenanceAsset asset : chart.getAssets()) {
            investment_eur += asset.getAmounts().getInvestment().getScenario_eur();
            maintenance_eurpyr += asset.getAmounts().getMaintenancePerYear().getScenario_eur();
            costsPerYear_eurpyr += asset.getAmounts().getCostsPerYear_eurpyr();
        }
        CapexMaintenanceAmounts together = chart.tickedAssets(ALL_ASSETS);

        assertTrue(investment_eur > 0 && maintenance_eurpyr > 0, "the assets of the area cost money");
        assertEquals(YEARS_OF_ALL_ASSETS, together.getLifetime_yr(), 0.0);
        assertClose(investment_eur, together.getInvestment().getScenario_eur(), "investment");
        assertClose(maintenance_eurpyr, together.getMaintenancePerYear().getScenario_eur(), "running costs");
        assertClose(costsPerYear_eurpyr, together.getCostsPerYear_eurpyr(), "costs per year");
        assertClose(costsPerYear_eurpyr * YEARS_OF_ALL_ASSETS, together.getCostsOverLifetime_eur(), "costs over twenty years");
        assertYears("all assets", together, YEARS_OF_ALL_ASSETS, investment_eur, maintenance_eurpyr);
    }

    @Test
    void onlyTheTickedAssetTypesCountForTheAmountsTogether() {
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, energyModel.getRapidRunData(), null);
        CapexMaintenanceAmounts solarPanels = assetOf(chart, CapexMaintenanceAssetType.PHOTOVOLTAIC).getAmounts();
        CapexMaintenanceAmounts onlySolarPanels = chart.tickedAssets(new CapexMaintenanceAssetType[] {CapexMaintenanceAssetType.PHOTOVOLTAIC});
        CapexMaintenanceAmounts none = chart.tickedAssets(new CapexMaintenanceAssetType[0]);

        assertClose(solarPanels.getInvestment().getScenario_eur(), onlySolarPanels.getInvestment().getScenario_eur(), "investment");
        assertClose(solarPanels.getMaintenancePerYear().getScenario_eur(), onlySolarPanels.getMaintenancePerYear().getScenario_eur(), "running costs");
        assertClose(solarPanels.getCostsPerYear_eurpyr(), onlySolarPanels.getCostsPerYear_eurpyr(), "costs per year");
        assertEquals(0.0, none.getInvestment().getScenario_eur(), 0.0);
        assertEquals(0.0, none.getCostsPerYear_eurpyr(), 0.0);
    }

    @Test
    void withoutACurrentSituationThereIsNothingToEarnBack() {
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, energyModel.getRapidRunData(), null);

        assertNull(paybackOf(chart, null));
        assertNull(chart.tickedAssets(ALL_ASSETS).getInvestment().getCurrentSituation_eur());
        assertNull(chart.tickedAssets(ALL_ASSETS).getMaintenancePerYear().getChange_eur());
    }

    /**
     * More solar panels: the added investment is that of the extra panels. What the scenario saves per year,
     * after the extra running costs, earns it back.
     */
    @Test
    void theCompanyWithMoreSolarPanelsEarnsItsAddedInvestmentBack() {
        J_RapidRunData scenario = changedCompany.getRapidRunData();
        J_RapidRunData currentSituation = changedCompany.v_originalRapidRunData;
        assertNotNull(currentSituation, "the company delivered own data, so there is a current situation");
        assertFalse(scenario == currentSituation, "the second run made new results");
        double savingOnEnergyAndConnection_eurpyr = 50_000.0;

        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, scenario, currentSituation);
        CapexMaintenance ofCurrentSituation = CapexMaintenanceChart.of(energyModel, currentSituation, null);
        CapexMaintenanceAmounts together = chart.tickedAssets(ALL_ASSETS);
        CapexMaintenancePayback payback = paybackOf(chart, savingOnEnergyAndConnection_eurpyr);

        // Next to the scenario stands the current situation. A higher investment is neither good nor bad.
        assertClose(ofCurrentSituation.tickedAssets(ALL_ASSETS).getInvestment().getScenario_eur(), together.getInvestment().getCurrentSituation_eur(), "investment now");
        assertClose(ofCurrentSituation.tickedAssets(ALL_ASSETS).getMaintenancePerYear().getScenario_eur(), together.getMaintenancePerYear().getCurrentSituation_eur(), "running costs now");
        double addedInvestment_eur = together.getInvestment().getChange_eur();
        double addedMaintenance_eurpyr = together.getMaintenancePerYear().getChange_eur();
        assertTrue(addedInvestment_eur > 0, "the extra solar panels cost money");
        assertTrue(addedMaintenance_eurpyr > 0, "and cost money to keep running");
        assertNull(together.getInvestment().getChangeIsFavourable());
        assertEquals(Boolean.FALSE, together.getMaintenancePerYear().getChangeIsFavourable());

        // Only solar panels were added, so the added investment is the whole difference.
        assertClose(addedInvestment_eur, payback.getAddedInvestment_eur(), "added investment");
        double saving_eurpyr = savingOnEnergyAndConnection_eurpyr - addedMaintenance_eurpyr;
        assertClose(saving_eurpyr, payback.getSavingPerYear_eurpyr(), "saving per year");
        assertClose(addedInvestment_eur, payback.getPaybackTime_yr() * payback.getSavingPerYear_eurpyr(), "payback time x saving");
        assertClose(saving_eurpyr / addedInvestment_eur, payback.getReturnPerYear_fr(), "return per year");
        assertClose(
                (saving_eurpyr * YEARS_OF_ALL_ASSETS - addedInvestment_eur) / addedInvestment_eur,
                payback.getReturnOverLifetime_fr(),
                "return over the lifetime"
        );

        // The two lines of the chart cross where the investment is earned back.
        Double[] costs_eur = payback.getCumulativeAddedCosts_eur();
        Double[] savings_eur = payback.getCumulativeSaving_eur();
        assertEquals(YEARS_OF_ALL_ASSETS + 1, costs_eur.length);
        assertEquals(YEARS_OF_ALL_ASSETS + 1, savings_eur.length);
        assertClose(addedInvestment_eur, costs_eur[0], "the costs start at the added investment");
        assertEquals(0.0, savings_eur[0], 0.0);
        assertClose(addedInvestment_eur, payback.getYearlyAddedCosts_eur()[0], "the first bar is the added investment");
        assertClose(addedMaintenance_eurpyr, payback.getYearlyAddedCosts_eur()[1], "every later bar is the extra running costs");
        double paybackTime_yr = payback.getPaybackTime_yr();
        assertTrue(paybackTime_yr > 0 && paybackTime_yr < YEARS_OF_ALL_ASSETS, "earned back within the twenty years: " + paybackTime_yr);
        int yearBefore = (int) Math.floor(paybackTime_yr);
        assertTrue(savings_eur[yearBefore] <= costs_eur[yearBefore] * (1 + ROUNDING), "not yet earned back in year " + yearBefore);
        assertTrue(savings_eur[yearBefore + 1] >= costs_eur[yearBefore + 1] * (1 - ROUNDING), "earned back in year " + (yearBefore + 1));
        double costsAtPayback_eur = addedInvestment_eur + addedMaintenance_eurpyr * paybackTime_yr;
        assertClose(costsAtPayback_eur, savingOnEnergyAndConnection_eurpyr * paybackTime_yr, "the lines meet at the payback time");
    }

    /** A saving that is too small never earns the investment back. The return then shows the loss. */
    @Test
    void aSavingThatIsTooSmallNeverEarnsTheInvestmentBack() {
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, changedCompany.getRapidRunData(), changedCompany.v_originalRapidRunData);
        CapexMaintenancePayback payback = paybackOf(chart, 0.0);

        assertTrue(payback.getSavingPerYear_eurpyr() < 0, "the extra running costs are all that is left");
        assertNull(payback.getPaybackTime_yr());
        assertTrue(payback.getReturnPerYear_fr() < 0);
        assertTrue(payback.getReturnOverLifetime_fr() < -1);
    }

    /** Seen the other way round the scenario has fewer solar panels. That gives no money back. */
    @Test
    void anAssetTypeTheScenarioHasLessOfGivesNoMoneyBack() {
        CapexMaintenance chart = CapexMaintenanceChart.of(energyModel, changedCompany.v_originalRapidRunData, changedCompany.getRapidRunData());
        CapexMaintenancePayback payback = paybackOf(chart, 1_000.0);

        assertTrue(chart.tickedAssets(ALL_ASSETS).getInvestment().getChange_eur() < 0, "fewer solar panels");
        assertEquals(0.0, payback.getAddedInvestment_eur(), 0.0);
        assertNull(payback.getPaybackTime_yr());
        assertNull(payback.getReturnPerYear_fr());
        assertNull(payback.getReturnOverLifetime_fr());
        assertEquals(Boolean.TRUE, chart.tickedAssets(ALL_ASSETS).getMaintenancePerYear().getChangeIsFavourable());
    }

    /**
     * What the scenario saves per year is the difference in running costs: energy without VAT, the connection
     * and the running costs of the assets.
     */
    @Test
    void theSavingOfAConnectionIsTheDifferenceInEnergyConnectionAndRunningCosts() {
        ModelCostsDto costs = new ResultsBuilder().gcCostsDto(
                energyModel,
                changedCompany.getRapidRunData(),
                new Pair<>(CurrentSituation.COMPARED, changedCompany.v_originalRapidRunData)
        );
        double energyChange_eurpyr = costs.getEnergy().variant(EnergyCostVat.EXCLUDING_VAT).getAllCarriers().getNetCosts().getChange_eur();
        double connectionChange_eurpyr = costs.getConnection().getTotal().getChange_eur();
        double maintenanceChange_eurpyr = costs.getCapexMaintenance().tickedAssets(ALL_ASSETS).getMaintenancePerYear().getChange_eur();

        assertTrue(energyChange_eurpyr < 0, "more solar panels lower the energy costs");
        assertClose(
                -(energyChange_eurpyr + connectionChange_eurpyr + maintenanceChange_eurpyr),
                paybackOf(costs.getTotal()).getSavingPerYear_eurpyr(),
                "saving per year"
        );
        // The total costs count every asset type.
        assertClose(
                costs.getCapexMaintenance().variant(EnergyCostVat.INCLUDING_VAT).tickedAssets(ALL_ASSETS).getCostsPerYear_eurpyr(),
                costs.getTotal().getCapexMaintenance_eurpyr(),
                "assets in the total costs"
        );
    }

    /** The costs of each year: the investment at the start, the running costs after it, and all of it added up. */
    private static void assertYears(String where, CapexMaintenanceAmounts amounts, int years, double investment_eur, double maintenance_eurpyr) {
        Double[] yearly_eur = amounts.getYearlyCosts_eur();
        Double[] addedUp_eur = amounts.getCumulativeCosts_eur();
        assertEquals(years + 1, yearly_eur.length, where);
        assertEquals(years + 1, addedUp_eur.length, where);
        assertClose(investment_eur, yearly_eur[0], where + ": the first year is the investment");
        double sum_eur = 0.0;
        for (int year = 0; year <= years; year++) {
            if (year > 0) {
                assertClose(maintenance_eurpyr, yearly_eur[year], where + ": running costs of year " + year);
            }
            sum_eur += yearly_eur[year];
            assertClose(sum_eur, addedUp_eur[year], where + ": added up to year " + year);
        }
        assertClose(investment_eur + maintenance_eurpyr * years, addedUp_eur[years], where + ": everything added up");
    }

    private static void assertClose(double expected, double actual, String what) {
        assertEquals(expected, actual, Math.abs(expected) * ROUNDING, what);
    }

    private static CapexMaintenancePayback paybackOf(CapexMaintenance chart, Double saving_eurpyr) {
        return paybackOf(new ResultsBuilder().totalCostsDto(null, new EnergyCosts(), chart, saving_eurpyr));
    }

    private static CapexMaintenancePayback paybackOf(TotalCostsDto total) {
        return new TotalCosts(total.getEnergy_eurpyr(), total.getConnection_eurpyr(), total.getCapexMaintenance_eurpyr(), total.getTotal_eurpyr(), total.getSavingOnEnergyAndConnection_eurpyr(), total.getAddedInvestment_eur(), total.getAddedMaintenancePerYear_eurpyr()).getPayback();
    }

    private static CapexMaintenanceAsset assetOf(CapexMaintenance chart, CapexMaintenanceAssetType asset) {
        return Arrays.stream(chart.getAssets())
                .filter(candidate -> candidate.getAsset() == asset)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + asset));
    }
}
