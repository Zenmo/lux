package energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EAFlexProfile;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.*;

/**
 * FlexProfileManagementDefault: Does not shift profiles, just plays them as normal.
 */
public class FlexProfileManagementDefault implements I_FlexProfileManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;

    /**
     * Empty constructor for serialization
     */
    public FlexProfileManagementDefault() {
    }

    /**
     * Default constructor
     */
    public FlexProfileManagementDefault(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public void manageFlexProfiles(TimeVariables timeVariables) {
        gc.c_flexProfileAssets.forEach(flexProfile -> gc.f_updateFlexAssetFlows(flexProfile, 1.0, timeVariables));
    }

    public void restoreStates() {
        // Nothing to restore
    }

    @Override
    public String toString() {
        List<EAFlexProfile> flexProfiles = gc.c_flexProfileAssets;
        StringBuilder flexProfilesString = new StringBuilder();
        for (EAFlexProfile flexProfile : flexProfiles) {
            flexProfilesString.append(System.lineSeparator());
            flexProfilesString.append(flexProfile.toString());
        }

        return "FlexProfileManagementDefault: "
                + System.lineSeparator()
                + "Currently controlling EAFlexProfiles: "
                + flexProfilesString.toString();
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }
}
