package energy.lux.loader.dataclasses;

import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_PBL_DwellingType;
import energy.lux.engine.optionlists.OL_PBL_OwnershipType;
import energy.lux.loader.datarecords.PBLSpaceHeatingAndResidentsData;
import java.util.HashMap;
import java.util.Map;

/**
 * The PBL table for the space heating and the number of residents of a house, looked up by dwelling type,
 * construction period, ownership type, insulation label and regression population.
 */
public class PBLSpaceHeatingAndResidentsLookupTable {

    private record Key(OL_PBL_DwellingType dwellingType, Integer constructionPeriod, OL_PBL_OwnershipType ownershipType,
                       OL_GridConnectionInsulationLabel insulationLabel, Integer regressionPopulation) {}

    private final Map<Key, PBLSpaceHeatingAndResidentsData> rows = new HashMap<>();

    /** Adds a row. When an earlier row has the same key, the earlier row is kept: the sheet has such rows because A+ is read as A. */
    public void add(PBLSpaceHeatingAndResidentsData row) {
        rows.putIfAbsent(new Key(row.dwelling_type(), row.construction_period(), row.ownership_type(),
                row.insulation_label(), row.regression_population()), row);
    }

    public PBLSpaceHeatingAndResidentsData get(OL_PBL_DwellingType dwellingType, int constructionPeriod, OL_PBL_OwnershipType ownershipType,
                                               OL_GridConnectionInsulationLabel insulationLabel, int regressionPopulation) {
        PBLSpaceHeatingAndResidentsData row = rows.get(new Key(dwellingType, constructionPeriod, ownershipType, insulationLabel, regressionPopulation));
        if (row == null) {
            throw new RuntimeException("No matching PBL object found for space heating with dwellingType = " + dwellingType
                    + ", constructionPeriod = " + constructionPeriod + ", ownershipType = " + ownershipType
                    + ", insulationLabel = " + insulationLabel + ", regressionPopulation = " + regressionPopulation);
        }
        return row;
    }
}
