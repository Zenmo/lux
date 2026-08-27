package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.User;
import energy.lux.loader.optionlists.OL_UserGCAccessType;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;
import energy.lux.loader.utils.SecretsReaderUtil;
import java.nio.file.Path;
import java.util.Map;

public final class UserBuilder {

    private static final Path SECRETS = Path.of("demo/secrets.env"); // relative to the repo root, the working directory of every demo run

    private UserBuilder() {}

    public static User getUser() {
        Map<String, String> secrets = SecretsReaderUtil.readSecrets(SECRETS, "VALLUM_CLIENT_ID", "VALLUM_CLIENT_SECRET");
        return User.builder()
                .VALLUM_CLIENT_ID(secrets.get("VALLUM_CLIENT_ID"))
                .VALLUM_CLIENT_SECRET(secrets.get("VALLUM_CLIENT_SECRET"))
                .NBHAccessType(OL_UserNBHAccessType.FULL)   // every neighbourhood
                .GCAccessType(OL_UserGCAccessType.FULL)     // every company
                .build();
    }
}
