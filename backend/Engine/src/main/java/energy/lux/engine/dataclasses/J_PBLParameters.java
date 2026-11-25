package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.optionlists.*;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * J_PBLParameters
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_PBLParameters {
    private final OL_PBL_DwellingType dwellingType;
    private final OL_PBL_OwnershipType ownershipType;
    private final OL_GridConnectionInsulationLabel defaultInsulationLabel;
    private final double localFactor;
    private final double regionalClimateCorrectionFactor;

    // Used both when loading houses and when reading back a saved scenario.
    @JsonCreator
    public J_PBLParameters(
            @JsonProperty("dwellingType") OL_PBL_DwellingType dwellingType,
            @JsonProperty("ownershipType") OL_PBL_OwnershipType ownershipType,
            @JsonProperty("defaultInsulationLabel") OL_GridConnectionInsulationLabel defaultInsulationLabel,
            @JsonProperty("localFactor") Double localFactor,
            @JsonProperty("regionalClimateCorrectionFactor") Double regionalClimateCorrectionFactor
    ) {
        this.dwellingType = dwellingType;
        this.ownershipType = ownershipType;
        this.defaultInsulationLabel = defaultInsulationLabel;
        this.localFactor = localFactor;
        this.regionalClimateCorrectionFactor = regionalClimateCorrectionFactor;
    }

    public OL_PBL_DwellingType getDwellingType() {
        return dwellingType;
    }

    public OL_PBL_OwnershipType getOwnershipType() {
        return ownershipType;
    }

    public OL_GridConnectionInsulationLabel getDefaultInsulationLabel() {
        return defaultInsulationLabel;
    }

    public double getLocalFactor() {
        return localFactor;
    }

    public double getRegionalClimateCorrectionFactor() {
        return regionalClimateCorrectionFactor;
    }

    @Override
    public String toString() {
        return "PBL parameters: \n"
                + "dwellingType = "
                + dwellingType
                + ",\n ownershipType = "
                + ownershipType
                + ",\n defaultIsolationLabel = "
                + defaultInsulationLabel
                + ",\n localFactor = "
                + localFactor
                + ",\n regionalClimateCorrectionFactor = "
                + regionalClimateCorrectionFactor;
    }
}
