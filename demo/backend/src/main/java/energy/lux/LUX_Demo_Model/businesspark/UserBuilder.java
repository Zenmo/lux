package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.User;
import energy.lux.loader.optionlists.OL_UserGCAccessType;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;

public final class UserBuilder {

    private UserBuilder() {}

    public static User getUser() {
        return User.builder()
                .NBHAccessType(OL_UserNBHAccessType.FULL)   // every neighbourhood
                .GCAccessType(OL_UserGCAccessType.FULL)     // every company
                .build();
    }
}
