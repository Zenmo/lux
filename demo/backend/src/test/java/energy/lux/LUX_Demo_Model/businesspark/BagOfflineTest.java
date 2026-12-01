package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenmo.zummon.companysurvey.Survey;
import energy.lux.dto.CatalogResponse;
import energy.lux.dto.LoadWarnings;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.loader.datareader.DataReader;
import energy.lux.service.SessionRegistry;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * When the building service (BAG) cannot be reached while the business park loads, the model still loads
 * without those buildings, and the catalog tells the screen so it can warn the user.
 */
public class BagOfflineTest {

    /** The demo's own survey companies, with a building service that is down. */
    private static final class OfflineBagCompanyBuilder extends ZormCompanyBuilderBusinesspark {
        @Override
        protected void f_loadBagBuildings(DataReader db, List<Survey> surveys) {
            throw new RuntimeException("the building service cannot be reached");
        }
    }

    @Test
    void theModelStillLoadsAndTheCatalogWarnsThatTheBuildingServiceWasOffline() {
        SurveyProvider.assertFixture();
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        SessionRegistry registry = new SessionRegistry(List.of(new SessionRegistry.DatasetSpec(
                project,
                () -> Loader.builder()
                        .project(project)
                        .user(User.builder().build())
                        .db(new DataReaderBusinesspark())
                        .zormCompanyBuilder(new OfflineBagCompanyBuilder())
                        .build(),
                InputCatalogFactory.builder().project(project).build()
        )));
        String dataset = project.project_name();
        try {
            SimulationSession session = registry.getSession(dataset);

            assertFalse(session.em.UtilityConnections.isEmpty(), "the companies are still made");
            CatalogResponse catalog = session.getCatalog();
            assertTrue(catalog.getLoadWarnings().contains(LoadWarnings.BAG_API_OFFLINE), catalog.getLoadWarnings().toString());
        } finally {
            registry.closeSession(dataset);
        }
    }
}
