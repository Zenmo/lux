package energy.lux.uiservices.serialization;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

public final class SerializerUtil {

    private static final JsonMapper objectMapper = JsonMapper.builder()
            .changeDefaultVisibility(vc -> vc
                    .withFieldVisibility(JsonAutoDetect.Visibility.ANY)
                    .withGetterVisibility(JsonAutoDetect.Visibility.NONE)
                    .withIsGetterVisibility(JsonAutoDetect.Visibility.NONE)
                    .withSetterVisibility(JsonAutoDetect.Visibility.NONE)
                    .withCreatorVisibility(JsonAutoDetect.Visibility.NONE))
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            // Without this a final field is written and never read back, so it silently keeps whatever its
            // initializer gave the fresh object: GridConnection.p_uid would be a NEW uuid on every restore
            // while the maps keyed on it (c_scenarioMap_Current/_Future, additionalVehicles,
            // mappingOfVehiclesPerCharger) still hold the old keys, and a final collection would come back empty.
            .enable(MapperFeature.ALLOW_FINAL_FIELDS_AS_MUTATORS)
            .build();

    private SerializerUtil() {}

    public static String serialize(Object object) {
        System.out.println("Starting serialisation of " + object.getClass().getSimpleName() + "...");
        String json = objectMapper.writeValueAsString(object);
        System.out.println("Serialisation complete.");
        return json;
    }

    public static <T> T deserialize(String json, Class<T> type) {
        return objectMapper.readValue(json, type); //todo: Check if this is enough or we need to make it more complex like in anylogic.
    }


        ////Anylogic era code (already cleaned up a bit to what we gonna need here (interface connections no longer needed for example, justl ike gis styling, etc.))
        /*

        v_objectMapper = new ObjectMapper();
        v_objectMapper.registerModule(new JavaTimeModule());
        f_addMixins();

        UserScenarioRepository repository = f_getUserScenarioRepository();

        var scenarioList = repository.listUserScenarios();

        // Deserialize the JSON into a new EnergyModel instance:
        var jsonStream = repository.fetchUserScenarioContent(scenarioList.get(index).getId());

        J_ModelSave saveObject = v_objectMapper.readValue(jsonStream, J_ModelSave.class);

        // Check last saved date, compare to current status of projectdata.
        if (!java.util.Objects.equals(saveObject.projectDataLastModifiedDate, zero_Interface.zero_loader.v_projectDataLastChangedDate)) {
            traceln("Current data last modified date: %s", zero_Interface.zero_loader.v_projectDataLastChangedDate);
            traceln("Save-file data last modified date: %s", saveObject.projectDataLastModifiedDate);
            getExperimentHost().showMessageDialog("Het opgeslagen scenario bevat data die niet overeenkomt met de huidige dataset in de data portal.");
            System.err.println("Data-last-changed-dates DON'T match!");
        } else {
		traceln("Current data last modified date: %s", zero_Interface.zero_loader.v_projectDataLastChangedDate);
		traceln("Save-file data last modified date: %s", saveObject.projectDataLastModifiedDate);
		traceln("Data-last-changed-dates match!");


		EnergyModel deserializedEnergyModel = saveObject.energyModel;

		// Reconstruct all Agents
		f_reconstructEnergyModel(deserializedEnergyModel);
		f_reconstructGridConnections(deserializedEnergyModel);
		f_reconstructActors(deserializedEnergyModel);
		f_reconstructGridNodes(deserializedEnergyModel, saveObject.c_gridNodes);
		f_reconstructGIS_Objects(deserializedEnergyModel, saveObject.c_GISObjects);

        // get heatingTypeHashmap from 'old' energyModel. Not needed right? Why?
        deserializedEnergyModel.c_defaultHeatingStrategies = zero_Interface.energyModel.c_defaultHeatingStrategies;

        deserializedEnergyModel.f_startAfterDeserialisation();

        f_setEngineInputDataAfterDeserialisation(deserializedEnergyModel);


        // Putting back the ordered collections -> Stored in engine now, not needed anymore?
        f_reconstructOrderedCollections(saveObject);

        }
        */
}
