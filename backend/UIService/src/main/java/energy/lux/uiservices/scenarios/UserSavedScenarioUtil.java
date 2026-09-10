package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.uiservices.serialization.SerializerUtil;
import energy.lux.uplux.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UserSavedScenarioUtil {

    public static String scenarioInfoForUserSavedScenarioDutch = "Dit is een custom scenario opgeslagen door de gebruiker.";
    public static String scenarioInfoForUserSavedScenarioEnglish = "This is a custom scenario saved by the user.";

    public static List<I_Scenario> getStoredUserSavedScenarios(User user, LoaderProjectSettings projectSettings){
        if ( user.userIdToken() == null || user.userIdToken().isEmpty()) {
            System.out.println("No user found, no user scenarios have been loaded in.");
            return new ArrayList<>();
        }

        //Create userSavedScenarios list
        List<I_Scenario> userSavedScenarios = new ArrayList<>();

        //Get all user saved scenarios from the user project repository
        UserScenarioRepository repository = f_getUserScenarioRepository(user, projectSettings);
        List<energy.lux.uplux.ScenarioSummary> scenarioList = repository.listUserScenarios();

        //Loop over all user saved scenarios
        for (ScenarioSummary scenarioSummary : scenarioList) {
            String scenarioName = scenarioSummary.getName();
            String energyModelJSON;
            try(InputStream inputStream = repository.fetchUserScenarioContent(scenarioSummary.getId())){
                energyModelJSON = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                userSavedScenarios.add(new SerializedScenario(scenarioName, scenarioName, scenarioInfoForUserSavedScenarioDutch, scenarioInfoForUserSavedScenarioEnglish, energyModelJSON));
            }
            catch (IOException e) {
                System.out.println("Loading user saved scenario has failed.");
                e.printStackTrace();
            }
        }

        return userSavedScenarios;
    }

    public static void storeUserSavedScenario(String scenarioName, EnergyModel energyModel, ScenarioManager scenarioManager, User user, LoaderProjectSettings projectSettings){
        if ( user.userIdToken() == null || user.userIdToken().isEmpty()) {
            System.out.println("Niet mogelijk om scenario's op te slaan. Er is geen gebruiker ingelogd.");
            return;
        }

        try {
            //Serialize the Energy model
            String energyModelJSONString = SerializerUtil.serialize(energyModel);

            //Store in model scenario manager
            scenarioManager.addScenario(new SerializedScenario(scenarioName, scenarioName, scenarioInfoForUserSavedScenarioDutch, scenarioInfoForUserSavedScenarioEnglish, energyModelJSONString));

            //Save model in uplux as well
            System.out.println("Trying to save to uplux...");
            try {
                //Get user repository from lux
                UserScenarioRepository repository = f_getUserScenarioRepository(user, projectSettings);

                //Store scenario in that repository
                repository.saveUserScenario(scenarioName, energyModelJSONString.getBytes());

                System.out.println("Scenario saved to uplux.");
            }
            catch (Exception e) {
                System.out.println("Saving scenario to uplux has failed.");
                e.printStackTrace();
            }
        }
        catch (Exception e) {
            System.out.println("Saving scenario has failed.");
            e.printStackTrace();
        }
    }

    private static UserScenarioRepository f_getUserScenarioRepository(User user, LoaderProjectSettings projectSettings){
        UserScenarioRepository repository;
        try{
            repository = UserScenarioRepository.builder()
                    .userIdToken(user.userIdToken())
                    .modelName(projectSettings.project_name())
                    .build();
        }
        catch(Exception e) {
            System.out.println("Warning: NO correct userIdToken found, trying to read it as a UUID instead!");
            repository = UserScenarioRepository.builder()
                    .userId(UUID.fromString(user.userIdToken()))
                    .modelName(projectSettings.project_name())
                    .build();
        }
        return repository;
    }
}


