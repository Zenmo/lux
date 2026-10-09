package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CarrierProfile;
import energy.lux.dto.EnergyCarrier;
import energy.lux.dto.PeriodBars;
import energy.lux.dto.ProfileSide;
import energy.lux.dto.ResultsData;
import energy.lux.dto.TotalsBar;
import energy.lux.dto.TotalsBarPart;
import energy.lux.dto.TotalsBarPartKind;
import energy.lux.dto.TotalsBarSide;
import energy.lux.dto.TotalsPeriod;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The results for heat and for all energy carriers, on a real model.
 *
 * <p>The bars and bands are put together from the totals the year run keeps. These tests check that
 * what is served still adds up to those totals, for the area, one connection and a group.
 */
public class OtherCarriersResultsDataTest {

    /** Parts under 1 kWh are left out of a bar, so a bar may miss that much per carrier. */
    private static final double LEFT_OUT_MWH = 0.01;

    private static EnergyModel energyModel;

    @BeforeAll
    static void loadAndRunBusinesspark() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.f_runRapidSimulation();
    }

    @Test
    void theAreaBarsOfAllCarriersAddUpToTheYearTotals() {
        J_RapidRunData run = energyModel.getRapidRunData();

        ResultsData results = session().getResultsData(ResultsScopeRequest.Model.INSTANCE);

        assertEquals(
                List.of(TotalsPeriod.values()),
                Arrays.stream(results.getCarrierTotals()).map(PeriodBars::getPeriod).toList());
        double yearImport_MWh = bar(results.getCarrierTotals(), TotalsPeriod.YEAR, TotalsBarSide.IMPORT).getTotal_MWh();
        double yearExport_MWh = bar(results.getCarrierTotals(), TotalsPeriod.YEAR, TotalsBarSide.EXPORT).getTotal_MWh();
        assertTrue(yearImport_MWh > 0.0, "the area imports energy");
        assertEquals(run.getTotalEnergyImport_MWh(), yearImport_MWh, LEFT_OUT_MWH);
        assertEquals(run.getTotalEnergyExport_MWh(), yearExport_MWh, LEFT_OUT_MWH);

        // Day and night are the two halves of the year, and so are weekdays and weekends.
        assertEquals(yearImport_MWh,
                bar(results.getCarrierTotals(), TotalsPeriod.DAYTIME, TotalsBarSide.IMPORT).getTotal_MWh()
                        + bar(results.getCarrierTotals(), TotalsPeriod.NIGHTTIME, TotalsBarSide.IMPORT).getTotal_MWh(),
                LEFT_OUT_MWH);
        assertEquals(yearExport_MWh,
                bar(results.getCarrierTotals(), TotalsPeriod.WEEKDAY, TotalsBarSide.EXPORT).getTotal_MWh()
                        + bar(results.getCarrierTotals(), TotalsPeriod.WEEKEND, TotalsBarSide.EXPORT).getTotal_MWh(),
                LEFT_OUT_MWH);

        for (PeriodBars period : results.getCarrierTotals()) {
            for (TotalsBar bar : period.getBars()) {
                double shares_pct = 0.0;
                for (TotalsBarPart part : bar.getParts()) {
                    shares_pct += part.getShare_pct();
                }
                if (bar.getParts().length > 0) {
                    assertEquals(100.0, shares_pct, 1e-6, "the parts of a bar make up the whole bar");
                }
            }
        }
    }

    @Test
    void theAreaHeatBarsHoldTheHeatTheYearRunCounted() {
        J_RapidRunData run = energyModel.getRapidRunData();
        double spaceHeating_MWh = run.am_assetFlowsAccumulators_kW
                .get(OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh();
        double gasForHeating_MWh = run.am_totalConsumptionForHeating_kW
                .get(OL_EnergyCarriers.METHANE).getIntegral_MWh();

        ResultsData results = session().getResultsData(ResultsScopeRequest.Model.INSTANCE);

        assertEquals(spaceHeating_MWh, servedSpaceHeating_MWh(results, TotalsPeriod.YEAR), 0.0);
        assertEquals(gasForHeating_MWh, servedGasForHeating_MWh(results, TotalsPeriod.YEAR), 0.0);
        assertEquals(spaceHeating_MWh,
                servedSpaceHeating_MWh(results, TotalsPeriod.DAYTIME)
                        + servedSpaceHeating_MWh(results, TotalsPeriod.NIGHTTIME),
                1e-6);
        assertEquals(gasForHeating_MWh,
                servedGasForHeating_MWh(results, TotalsPeriod.WEEKDAY)
                        + servedGasForHeating_MWh(results, TotalsPeriod.WEEKEND),
                1e-6);
    }

    @Test
    void theAreaProfileBandsAreTheOtherCarriersOverTheYearAndTheTwoWeeks() {
        J_RapidRunData run = energyModel.getRapidRunData();
        double gasUsed_MWh = run.am_dailyAverageConsumptionAccumulators_kW
                .get(OL_EnergyCarriers.METHANE).getIntegral_MWh();

        ResultsData results = session().getResultsData(ResultsScopeRequest.Model.INSTANCE);

        CarrierProfile gas = Arrays.stream(results.getCarrierProfiles())
                .filter(profile -> profile.getCarrier() == EnergyCarrier.METHANE
                        && profile.getSide() == ProfileSide.CONSUMPTION)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the area uses gas, so gas is a band"));
        assertEquals(365, gas.getYearDaily_kW().length);
        assertEquals(672, gas.getSummerWeek_kW().length);
        assertEquals(672, gas.getWinterWeek_kW().length);
        double year_MWh = 0.0;
        for (Double dayAverage_kW : gas.getYearDaily_kW()) {
            year_MWh += dayAverage_kW * 24.0 / 1000.0;
        }
        // The daily values are rounded to watts, which adds up to a little over a year.
        assertEquals(gasUsed_MWh, year_MWh, 0.01);
        assertTrue(
                Arrays.stream(results.getCarrierProfiles())
                        .noneMatch(profile -> profile.getCarrier() == EnergyCarrier.ELECTRICITY),
                "electricity is drawn per device, not as a band of its own");
    }

    @Test
    void aConnectionWithoutHeatGetsNoHeatBars() {
        GridConnection withHeat = connection(true);
        GridConnection withoutHeat = connection(false);

        ResultsData heated = session().getResultsData(new ResultsScopeRequest.Connection(withHeat.p_gridConnectionID));
        ResultsData unheated = session().getResultsData(new ResultsScopeRequest.Connection(withoutHeat.p_gridConnectionID));

        assertEquals(7, heated.getHeatTotals().length);
        assertEquals(0, unheated.getHeatTotals().length);
        assertEquals(7, unheated.getCarrierTotals().length);
    }

    /** For a group, all carriers are served for the year and the two weeks only. Heat has every period. */
    @Test
    void aGroupGetsItsBlocksAndTheModelIsLeftAsItWas() {
        List<String> members = energyModel.c_gridConnections.stream()
                .filter(gc -> gc.v_isActive && usesHeat(gc))
                .limit(2)
                .map(gc -> gc.p_gridConnectionID)
                .toList();
        assertEquals(2, members.size());
        int actorsBefore = energyModel.c_actors.size();

        ResultsData results = session().getResultsData(new ResultsScopeRequest.Coop(null, members));

        assertEquals(7, results.getHeatTotals().length);
        assertEquals(
                List.of(TotalsPeriod.YEAR, TotalsPeriod.WINTER_WEEK, TotalsPeriod.SUMMER_WEEK),
                Arrays.stream(results.getCarrierTotals()).map(PeriodBars::getPeriod).toList());
        assertTrue(bar(results.getHeatTotals(), TotalsPeriod.YEAR, TotalsBarSide.USE).getTotal_MWh() > 0.0);
        assertEquals(actorsBefore, energyModel.c_actors.size());
    }

    /** A group's heat by day is what its members use by day, and the night is the rest of the year. */
    @Test
    void aGroupsHeatByDayAndWeekendIsItsMembersAddedUp() {
        List<GridConnection> members = energyModel.c_gridConnections.stream()
                .filter(gc -> gc.v_isActive && usesHeat(gc))
                .limit(2)
                .toList();
        double membersDay_MWh = 0.0;
        double membersWeekend_MWh = 0.0;
        double membersYear_MWh = 0.0;
        for (GridConnection member : members) {
            J_RapidRunData run = member.getRapidRunData();
            membersDay_MWh += run.am_assetFlowsDaytime_kW
                    .get(OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh();
            membersWeekend_MWh += run.am_assetFlowsWeekend_kW
                    .get(OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh();
            membersYear_MWh += run.am_assetFlowsAccumulators_kW
                    .get(OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh();
        }
        assertTrue(membersDay_MWh > 0.0 && membersWeekend_MWh > 0.0, "the members heat by day and in the weekend");

        ResultsData results = session().getResultsData(new ResultsScopeRequest.Coop(
                null, members.stream().map(gc -> gc.p_gridConnectionID).toList()));

        assertEquals(membersDay_MWh, servedSpaceHeating_MWh(results, TotalsPeriod.DAYTIME), 1e-6);
        assertEquals(membersWeekend_MWh, servedSpaceHeating_MWh(results, TotalsPeriod.WEEKEND), 1e-6);
        assertEquals(membersYear_MWh - membersDay_MWh,
                servedSpaceHeating_MWh(results, TotalsPeriod.NIGHTTIME), 1e-6);
        assertEquals(membersYear_MWh - membersWeekend_MWh,
                servedSpaceHeating_MWh(results, TotalsPeriod.WEEKDAY), 1e-6);
    }

    private static boolean usesHeat(GridConnection gridConnection) {
        J_RapidRunData run = gridConnection.getRapidRunData();
        return run != null
                && run.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.spaceHeating_kW)
                && run.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh() > 1.0;
    }

    private static GridConnection connection(boolean withHeat) {
        return energyModel.c_gridConnections.stream()
                .filter(gc -> gc.v_isActive && gc.getRapidRunData() != null)
                .filter(gc -> withHeat
                        ? usesHeat(gc)
                        : !gc.getRapidRunData().activeEnergyCarriers.contains(OL_EnergyCarriers.HEAT))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the business park needs a connection " + (withHeat ? "with" : "without") + " heat"));
    }

    private static TotalsBar bar(PeriodBars[] periods, TotalsPeriod period, TotalsBarSide side) {
        PeriodBars found = Arrays.stream(periods)
                .filter(candidate -> candidate.getPeriod() == period)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no bars for " + period));
        return Arrays.stream(found.getBars())
                .filter(candidate -> candidate.getSide() == side)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no " + side + " bar for " + period));
    }

    /** One part's amount, or 0 when the bar leaves it out. */
    private static double part(
            PeriodBars[] periods,
            TotalsPeriod period,
            TotalsBarSide side,
            TotalsBarPartKind kind,
            EnergyCarrier carrier) {
        return Arrays.stream(bar(periods, period, side).getParts())
                .filter(candidate -> candidate.getKind() == kind
                        && (carrier == null || carrier == candidate.getCarrier()))
                .mapToDouble(TotalsBarPart::getValue_MWh)
                .sum();
    }

    private static double servedSpaceHeating_MWh(ResultsData results, TotalsPeriod period) {
        return part(results.getHeatTotals(), period, TotalsBarSide.USE, TotalsBarPartKind.SPACE_HEATING, null);
    }

    private static double servedGasForHeating_MWh(ResultsData results, TotalsPeriod period) {
        return part(
                results.getHeatTotals(), period, TotalsBarSide.SOURCE, TotalsBarPartKind.FUEL, EnergyCarrier.METHANE);
    }

    private static SimulationSession session() {
        return new SimulationSession(
                energyModel,
                InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel),
                "businesspark", "Bedrijventerrein");
    }
}
