package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.User;
import energy.lux.loader.optionlists.OL_UserGCAccessType;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;

public final class UserBuilder {

    private UserBuilder() {}

    public static User getUser() {
        return User.builder()
                .VALLUM_CLIENT_ID(System.getenv("VALLUM_CLIENT_ID"))
                .VALLUM_CLIENT_SECRET(System.getenv("VALLUM_CLIENT_SECRET"))
                .NBHAccessType(OL_UserNBHAccessType.FULL)   // every neighbourhood
                .GCAccessType(OL_UserGCAccessType.FULL)     // every company
                .build();
    }
}
