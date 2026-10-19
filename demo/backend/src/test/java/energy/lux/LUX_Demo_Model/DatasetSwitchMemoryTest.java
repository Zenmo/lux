package energy.lux.LUX_Demo_Model;

import static org.junit.jupiter.api.Assertions.assertNull;

import energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark;
import energy.lux.LUX_Demo_Model.businesspark.SurveyProvider;
import energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark;
import energy.lux.LUX_Demo_Model.woonwijk.DataReaderWoonwijk;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.Loader;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.lang.ref.WeakReference;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Switching from one demo model to another frees the memory of the first, so only the model on screen is kept.
 */
public class DatasetSwitchMemoryTest {

    @Test
    void switchingToAnotherModelFreesTheOneBefore() throws InterruptedException {
        SurveyProvider.assertFixture();
        ProjectSettings businesspark = energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings();
        ProjectSettings woonwijk = energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings();
        SessionRegistry sessions = new SessionRegistry(List.of(
                new SessionRegistry.DatasetSpec(
                        businesspark,
                        () -> Loader.builder()
                                .project(businesspark)
                                .user(energy.lux.LUX_Demo_Model.businesspark.UserBuilder.getUser())
                                .db(new DataReaderBusinesspark())
                                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                                .build(),
                        InputCatalogFactory.builder().project(businesspark).build()
                ),
                new SessionRegistry.DatasetSpec(
                        woonwijk,
                        () -> Loader.builder()
                                .project(woonwijk)
                                .user(energy.lux.LUX_Demo_Model.woonwijk.UserBuilder.getUser())
                                .db(new DataReaderWoonwijk())
                                .build(),
                        InputCatalogFactory.builder().project(woonwijk).build()
                )
        ));

        WeakReference<EnergyModel> first = new WeakReference<>(sessions.getSession(businesspark.project_name()).em);
        System.out.printf("heap in use with %s open: %d MB%n", businesspark.project_name(), heapInUseAfterCollection_MB());
        sessions.getSession(woonwijk.project_name());
        System.out.printf("heap in use after switching to %s: %d MB%n", woonwijk.project_name(), heapInUseAfterCollection_MB());

        assertNull(first.get(), "the model switched away from is still in memory");
    }

    private static long heapInUseAfterCollection_MB() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(100);
        }
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }
}
