package energy.lux.loader;

import energy.lux.loader.optionlists.OL_UserGCAccessType;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;
import java.util.List;
import lombok.Builder;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * User
 */

@Data
@Builder(toBuilder = true)
@Accessors(fluent = true)
public class User {

    // Vallum
    String PROJECT_CLIENT_ID;
    String PROJECT_CLIENT_SECRET;

    public void clearVallumUser() {
        this.PROJECT_CLIENT_ID = null;
        this.PROJECT_CLIENT_SECRET = null;
    }

    // User id token (Used for storing scenarios for example)
    String userIdToken;

    // User accessible NBH
    @Builder.Default
    OL_UserNBHAccessType NBHAccessType = OL_UserNBHAccessType.FULL;

    List<String> accessibleNBH;

    //User GC acces type
    @Builder.Default
    OL_UserGCAccessType GCAccessType = OL_UserGCAccessType.FULL;

    List<String> accessibleCompanyIDs;
}
