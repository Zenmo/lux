package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.CarrierSelection;
import energy.lux.dto.ProfilesMember;
import energy.lux.dto.ProfilesPeriod;
import energy.lux.dto.ProfilesSeries;
import energy.lux.dto.ProfilesSide;
import energy.lux.dto.ProfilesStack;
import energy.lux.dto.ProfilesWindow;
import energy.lux.dto.ResultsData;
import energy.lux.dto.TotalsItem;
import energy.lux.dto.TotalsPart;
import energy.lux.dto.TotalsPeriod;
import energy.lux.dto.TotalsPeriodTotal;
import energy.lux.dto.TotalsSplit;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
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
 * The profile and totals charts on the real business park: a peak week or day is the year data over the same
 * hours, every total equals its parts, and electricity per period equals the model's own totals.
 */
public class ProfilesTotalsResultsTest {
    private static final double ROUNDING_kW = 0.002;
    private static final double ROUNDING_MWh = 1e-6;
    private static final List<String> GROUP = List.of("1128", "1129", "SF1", "1122");

    private static EnergyModel energyModel;
    private static SimulationSession session;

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
        session = new SimulationSession(
                energyModel,
                InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel),
                "businesspark", "Bedrijventerrein");
    }

    @Test
    void aPeakWindowIsTheYearDataOverTheSameHours() {
        for (ResultsData results : List.of(area(), connection("1128"), group())) {
            ProfilesWindow year = window(results, ProfilesPeriod.YEAR);
            ProfilesStack yearElectricity = stack(year, CarrierSelection.ELECTRICITY);
            double timeStep_h = results.getTimeParameters().getTimeStep_h();
            for (ProfilesPeriod period : List.of(
                    ProfilesPeriod.PEAK_WEEK_DELIVERY, ProfilesPeriod.PEAK_WEEK_FEEDIN,
                    ProfilesPeriod.PEAK_DAY_DELIVERY, ProfilesPeriod.PEAK_DAY_FEEDIN)) {
                ProfilesWindow window = window(results, period);
                int from = (int) Math.round(window.getStart_h() / timeStep_h);
                int steps = (int) Math.round(window.getHours() / timeStep_h);
                assertEquals(steps, window.getBalance_kW().length, period + ": a full window");
                assertTrue(from >= 0 && from + steps <= results.getYearBalance_kW().length, period + ": inside the year");
                for (int i = 0; i < steps; i++) {
                    assertEquals(results.getYearBalance_kW()[from + i], window.getBalance_kW()[i], period + ": net line");
                }
                ProfilesStack electricity = stack(window, CarrierSelection.ELECTRICITY);
                assertSameCut(yearElectricity.getConsumption(), electricity.getConsumption(), from, steps, period);
                assertSameCut(yearElectricity.getProduction(), electricity.getProduction(), from, steps, period);
            }
        }
    }

    @Test
    void thePeakDayIsCentredOnThePeak() {
        ResultsData results = area();
        double timeStep_h = results.getTimeParameters().getTimeStep_h();
        Double[] balance = results.getYearBalance_kW();
        int highest = 0;
        for (int i = 1; i < balance.length; i++) {
            if (balance[i] > balance[highest]) {
                highest = i;
            }
        }
        double expected_h = Math.min(balance.length * timeStep_h - 24, Math.max(0, highest * timeStep_h - 12));
        assertEquals(expected_h, window(results, ProfilesPeriod.PEAK_DAY_DELIVERY).getStart_h(), 1e-9);
    }

    @Test
    void everyTotalIsTheSumOfItsSeries() {
        for (ResultsData results : List.of(area(), connection("1128"), group())) {
            for (ProfilesWindow window : results.getProfiles().getWindows()) {
                for (ProfilesStack stack : window.getStacks()) {
                    assertTotal(stack.getConsumption(), false);
                    assertTotal(stack.getProduction(), false);
                    if (stack.getConsumption().getTotalDaily_kW().length > 0) {
                        assertTotal(stack.getConsumption(), true);
                    }
                }
            }
        }
    }

    @Test
    void theMembersOfAGroupAddUpToItsElectricity() {
        ResultsData results = group();
        ProfilesWindow week = window(results, ProfilesPeriod.PEAK_WEEK_DELIVERY);
        ProfilesMember[] members = week.getMembers();
        assertEquals(GROUP.size(), members.length);
        Double[] total = stack(week, CarrierSelection.ELECTRICITY).getConsumption().getTotal_kW();
        for (int i = 0; i < total.length; i++) {
            double sum = 0;
            for (ProfilesMember member : members) {
                sum += member.getConsumption_kW()[i];
            }
            assertEquals(total[i], sum, 0.01, "step " + i);
        }
    }

    @Test
    void electricityPerPeriodIsTheModelsOwn() {
        for (J_RapidRunData data : List.of(energyModel.v_rapidRunData, gridConnection("1128").getRapidRunData())) {
            ResultsData results = data == energyModel.v_rapidRunData ? area() : connection("1128");
            OL_EnergyCarriers electricity = OL_EnergyCarriers.ELECTRICITY;
            assertEquals(data.getTotalImport_MWh(electricity), imported(results, TotalsPeriod.YEAR), ROUNDING_MWh);
            assertEquals(data.getDaytimeImport_MWh(electricity), imported(results, TotalsPeriod.DAYTIME), ROUNDING_MWh);
            assertEquals(data.getNighttimeImport_MWh(electricity), imported(results, TotalsPeriod.NIGHTTIME), ROUNDING_MWh);
            assertEquals(data.getWeekendImport_MWh(electricity), imported(results, TotalsPeriod.WEEKEND), ROUNDING_MWh);
            assertEquals(data.getWeekdayImport_MWh(electricity), imported(results, TotalsPeriod.WEEKDAY), ROUNDING_MWh);
            assertEquals(data.getSummerWeekImport_MWh(electricity), imported(results, TotalsPeriod.SUMMER_WEEK), ROUNDING_MWh);
            assertEquals(data.getWinterWeekImport_MWh(electricity), imported(results, TotalsPeriod.WINTER_WEEK), ROUNDING_MWh);
            assertEquals(data.getTotalExport_MWh(electricity), exported(results, TotalsPeriod.YEAR), ROUNDING_MWh);
            assertEquals(data.getDaytimeExport_MWh(electricity), exported(results, TotalsPeriod.DAYTIME), ROUNDING_MWh);
            assertEquals(data.getWeekendExport_MWh(electricity), exported(results, TotalsPeriod.WEEKEND), ROUNDING_MWh);
            assertEquals(data.getTotalElectricitySelfConsumed_MWh(), item(results, TotalsPeriod.YEAR, TotalsItem.LOCALLY_GENERATED), ROUNDING_MWh);
        }
    }

    @Test
    void aGroupIsNettedByDayAndNightAndShowsEveryCarrierForTheYearAndTheWeeksOnly() {
        ResultsData results = group();
        assertEquals(
                imported(results, TotalsPeriod.YEAR),
                imported(results, TotalsPeriod.DAYTIME) + imported(results, TotalsPeriod.NIGHTTIME),
                ROUNDING_MWh
        );
        assertEquals(
                exported(results, TotalsPeriod.YEAR),
                exported(results, TotalsPeriod.WEEKDAY) + exported(results, TotalsPeriod.WEEKEND),
                ROUNDING_MWh
        );
        List<TotalsPeriod> allCarrierPeriods = Arrays.stream(results.getTotals().getPeriodTotals())
                .filter(total -> total.getSplit() == TotalsSplit.ALL_CARRIERS)
                .map(TotalsPeriodTotal::getPeriod)
                .toList();
        assertEquals(List.of(TotalsPeriod.YEAR, TotalsPeriod.WINTER_WEEK, TotalsPeriod.SUMMER_WEEK), allCarrierPeriods);
    }

    @Test
    void heatUseAndItsSourcesComeFromTheModelsHeatTotals() {
        J_RapidRunData data = energyModel.v_rapidRunData;
        ResultsData results = area();
        TotalsPeriodTotal heat = periodTotal(results, TotalsPeriod.YEAR, TotalsSplit.HEAT);
        double spaceHeating_MWh = data.am_assetFlowsAccumulators_kW
                .get(energy.lux.engine.optionlists.OL_AssetFlowCategories.spaceHeating_kW).getIntegral_MWh();
        double used = Arrays.stream(heat.getSides()[0].getParts())
                .filter(part -> part.getKey().equals("spaceHeating_kW"))
                .mapToDouble(TotalsPart::getValue_MWh)
                .sum();
        assertEquals(spaceHeating_MWh, used, ROUNDING_MWh);
        double gasBurned_MWh = data.am_totalConsumptionForHeating_kW.get(OL_EnergyCarriers.METHANE).getIntegral_MWh();
        double gasSource = Arrays.stream(heat.getSides()[1].getParts())
                .filter(part -> part.getKind().equals("carrier") && part.getKey().equals("METHANE"))
                .mapToDouble(TotalsPart::getValue_MWh)
                .sum();
        assertEquals(gasBurned_MWh, gasSource, ROUNDING_MWh);
        assertFalse(Arrays.stream(results.getProfiles().getWindows()).allMatch(window -> window.getStacks().length == 0));
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private static void assertSameCut(ProfilesSide year, ProfilesSide window, int from, int steps, ProfilesPeriod period) {
        assertEquals(year.getSeries().length, window.getSeries().length, period + ": same devices");
        for (int s = 0; s < year.getSeries().length; s++) {
            ProfilesSeries yearSeries = year.getSeries()[s];
            ProfilesSeries windowSeries = window.getSeries()[s];
            assertEquals(yearSeries.getKey(), windowSeries.getKey());
            for (int i = 0; i < steps; i++) {
                assertEquals(yearSeries.getKW()[from + i], windowSeries.getKW()[i], period + " " + yearSeries.getKey() + " step " + i);
            }
        }
    }

    private static void assertTotal(ProfilesSide side, boolean daily) {
        Double[] total = daily ? side.getTotalDaily_kW() : side.getTotal_kW();
        for (int i = 0; i < total.length; i++) {
            double sum = 0;
            for (ProfilesSeries series : side.getSeries()) {
                Double[] values = daily ? series.getDaily_kW() : series.getKW();
                sum += i < values.length ? values[i] : 0;
            }
            assertEquals(total[i], sum, ROUNDING_kW * Math.max(1, side.getSeries().length));
        }
    }

    private static double imported(ResultsData results, TotalsPeriod period) {
        return item(results, period, TotalsItem.EXTERNAL_SOURCES);
    }

    private static double exported(ResultsData results, TotalsPeriod period) {
        return item(results, period, TotalsItem.RETURNED_TO_GRID);
    }

    /** A part under the cut-off is left out, which reads as zero here. */
    private static double item(ResultsData results, TotalsPeriod period, TotalsItem item) {
        return Arrays.stream(periodTotal(results, period, TotalsSplit.SELF_CONSUMPTION).getSides())
                .flatMap(side -> Arrays.stream(side.getParts()))
                .filter(part -> part instanceof TotalsPart.Item one && one.getItem() == item)
                .mapToDouble(TotalsPart::getValue_MWh)
                .findFirst()
                .orElse(0.0);
    }

    private static TotalsPeriodTotal periodTotal(ResultsData results, TotalsPeriod period, TotalsSplit split) {
        return Arrays.stream(results.getTotals().getPeriodTotals())
                .filter(total -> total.getPeriod() == period && total.getSplit() == split)
                .findFirst()
                .orElseThrow();
    }

    private static ProfilesWindow window(ResultsData results, ProfilesPeriod period) {
        return Arrays.stream(results.getProfiles().getWindows())
                .filter(window -> window.getPeriod() == period)
                .findFirst()
                .orElseThrow();
    }

    private static ProfilesStack stack(ProfilesWindow window, CarrierSelection carrier) {
        return Arrays.stream(window.getStacks())
                .filter(stack -> stack.getCarrier() == carrier)
                .findFirst()
                .orElseThrow();
    }

    private static ResultsData area() {
        return session.getResultsData(ResultsScopeRequest.Model.INSTANCE);
    }

    private static ResultsData connection(String id) {
        return session.getResultsData(new ResultsScopeRequest.Connection(id));
    }

    private static ResultsData group() {
        String coopId = session.configureCustomCoop(GROUP);
        try {
            return session.getResultsData(new ResultsScopeRequest.Coop(coopId));
        } finally {
            session.removeCustomCoop();
        }
    }

    private static GridConnection gridConnection(String id) {
        return energyModel.c_gridConnections.stream()
                .filter(gc -> id.equals(gc.p_gridConnectionID))
                .findFirst()
                .orElseThrow();
    }
}
