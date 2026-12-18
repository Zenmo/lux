package energy.lux.esdl;

import energy.lux.engine.EnergyModel;
import esdl.EnergySystem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The ESDL file of a model and the results of its simulated year, in the format of TNO's Energy System Description
 * Language (ESDL v2605, written with TNO's library):
 * - the electricity grid from the top down, every grid node a transformer or bus with its capacity, linked through
 *   their ports;
 * - on every grid node with grid connections, their totals per time step: the electricity use without heating, the
 *   electricity for heating, the solar production, the heat demand, and where there are any, the wind production and
 *   what the grid batteries take;
 * - every time series as power in kW, rounded to the watt, with all its values in one attribute.
 * The file is checked against the model before it is returned: a model that does not add up gives no file.
 */
public final class EsdlExport {
    //The model runs its year without summer time; this is the offset of 1 January in the Netherlands
    private static final ZoneOffset WINTER_TIME = ZoneOffset.ofHours(1);
    private static final ZoneId NETHERLANDS = ZoneId.of("Europe/Amsterdam");

    private EsdlExport() {
    }

    /**
     * The ESDL file of a model whose year has been simulated.
     *
     * @param energyModel the model, as its year was last simulated
     * @param modelName   the name of the model, for the name and the area of the file
     * @return the file, in UTF-8
     * @throws IllegalStateException when the model has no results of its year or the file would not add up to them
     */
    public static byte[] export(EnergyModel energyModel, String modelName) {
        if (energyModel.v_rapidRunData == null) {
            throw new IllegalStateException("The model has no results of a simulated year");
        }
        EsdlGrid grid = EsdlGrid.of(energyModel);
        EsdlChecks.checkNodes(grid);
        EsdlChecks.checkRootsAreWholeArea(energyModel, grid);

        double timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
        int year = energyModel.p_timeParameters.getStartYear();
        OffsetDateTime start = OffsetDateTime
            .of(year, 1, 1, 0, 0, 0, 0, WINTER_TIME)
            .plusSeconds(Math.round(energyModel.p_timeParameters.getRunStartTime_h() * 3600));
        String exportedAt = ZonedDateTime.now(NETHERLANDS).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        EnergySystem energySystem = EsdlBuilder.energySystem(
                modelName + " - LUX " + exportedAt,
                description(modelName, exportedAt, year, timeStep_h, start),
                modelName,
                start,
                timeStep_h,
                grid
        );
        try {
            byte[] file = EsdlWriter.write(energySystem);
            EsdlChecks.checkReadBack(file, grid, timeStep_h);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String description(
            String modelName,
            String exportedAt,
            int year,
            double timeStep_h,
            OffsetDateTime start
    ) {
        return modelName
                + ", exported from LUX on "
                + exportedAt
                + ": the model with the settings it had then, and the"
                + " results of its simulated year "
                + year
                + ". The electricity grid from the top down, every grid node"
                + " with its capacity. On every grid node with grid connections, their totals per time step of "
                + Math.round(timeStep_h * 60)
                + " minutes: the electricity use without heating, the electricity for"
                + " heating, the solar production and the heat demand (space heating and hot water), and where there"
                + " are any, the wind production and what the grid batteries take. Power in kW, rounded to the watt, from "
                + start.toLocalDate()
                + " at UTC+1, without summer time. The voltages are the usual ones, not taken from"
                + " the model: 110 kV, 10 kV and 400 V.";
    }
}
