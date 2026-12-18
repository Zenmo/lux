package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.uiservices.serialization.SerializerUtil;
import energy.lux.uplux.*;

import static com.anylogic.engine.Utilities.traceln;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UserSavedScenarioUtil {

    public static String scenarioInfoForUserSavedScenarioDutch = "Dit is een custom scenario opgeslagen door de gebruiker.";
    public static String scenarioInfoForUserSavedScenarioEnglish = "This is a custom scenario saved by the user.";

    public static String userScenarioNameDutch(String scenarioName){
        return "Opgeslagen scenario: \"" + scenarioName + "\"";
    }
    public static String userScenarioNameEnglish(String scenarioName){
        return "Saved scenario: \"" + scenarioName + "\"";
    }

    public static UUID userScenarioUUID(String upluxScenarioId){
        return UUID.nameUUIDFromBytes(("lux.scenario.user:" + upluxScenarioId).getBytes(StandardCharsets.UTF_8));
    }

    public static List<I_Scenario> getStoredUserSavedScenarios(UserScenarioRepository userScenarioRepository){
        if (userScenarioRepository == null) {
            System.out.println("No user scenario repository found, no user scenarios have been loaded in.");
            return new ArrayList<>();
        }

        //Create userSavedScenarios list
        List<I_Scenario> userSavedScenarios = new ArrayList<>();

        //Get all user saved scenarios from the user project repository
        List<energy.lux.uplux.ScenarioSummary> scenarioList;
        try {
            scenarioList = userScenarioRepository.listUserScenarios();
        }
        catch (Exception e) {
            traceln("Could not reach the UPLUX user scenario repository: %s. No user scenarios have been loaded in.", e);
            return new ArrayList<>();
        }

        //Loop over all user saved scenarios
        for (ScenarioSummary scenarioSummary : scenarioList) {
            String scenarioName = scenarioSummary.getName();
            String scenarioId = scenarioSummary.getId();
            userSavedScenarios.add(new SerializedScenario(
                    userScenarioUUID(scenarioId),
                    userScenarioNameDutch(scenarioName),
                    userScenarioNameEnglish(scenarioName),
                    scenarioInfoForUserSavedScenarioDutch,
                    scenarioInfoForUserSavedScenarioEnglish,
                    () -> downloadUserScenario(userScenarioRepository, scenarioId)
            ));
        }

        return userSavedScenarios;
    }

    private static String downloadUserScenario(UserScenarioRepository userScenarioRepository, String scenarioId) {
        try (InputStream inputStream = userScenarioRepository.fetchUserScenarioContent(scenarioId)) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not download saved scenario " + scenarioId, exception);
        }
    }

    public static SerializedScenario storeUserSavedScenario(String scenarioName, EnergyModel energyModel, ScenarioManager scenarioManager, UserScenarioRepository userScenarioRepository){
        if ( userScenarioRepository == null) {
            System.out.println("Niet mogelijk om scenario's op te slaan. Er is geen gebruiker ingelogd.");
            return null;
        }

        try {
            //Serialize the Energy model
            String energyModelJSONString = SerializerUtil.serialize(energyModel);

            //Store in model scenario manager
            I_Scenario existingScenario = scenarioManager.getUserSavedScenarioByName(scenarioName);
            UUID scenarioUUID = existingScenario != null ? existingScenario.getScenarioUUID() : UUID.randomUUID();
            SerializedScenario scenario = new SerializedScenario(scenarioUUID, userScenarioNameDutch(scenarioName), userScenarioNameEnglish(scenarioName), scenarioInfoForUserSavedScenarioDutch, scenarioInfoForUserSavedScenarioEnglish, energyModelJSONString);
            if (existingScenario != null) {
                scenarioManager.replaceScenario(existingScenario, scenario);
            } else {
                scenarioManager.addScenario(scenario);
            }

            //Save model in uplux as well
            System.out.println("Trying to save to uplux...");
            try {
                //Store scenario in userScenarioRepository
                userScenarioRepository.saveUserScenario(scenarioName, energyModelJSONString.getBytes());

                System.out.println("Scenario saved to uplux.");
            }
            catch (Exception e) {
                System.out.println("Saving scenario to uplux has failed.");
                e.printStackTrace();
            }
            return scenario;
        }
        catch (Exception e) {
            System.out.println("Saving scenario has failed.");
            e.printStackTrace();
            return null;
        }
    }

    public static UserScenarioRepository f_getUserScenarioRepository(User user, LoaderProjectSettings projectSettings){
        // No user is logged in, so there are no user scenarios to load or save.
        if (user.userId() == null) {
            return null;
        }
        try {
            return UserScenarioRepository.builder()
                    .userId(UUID.fromString(user.userId()))
                    .modelName(projectSettings.project_name())
                    .build();
        } catch (Exception e) {
            traceln("Could not get a user scenario repository from UPLUX: %s. Continuing without user scenarios.", e);
            return null;
        }
    }
}


