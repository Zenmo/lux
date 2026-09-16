package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.serialization.SerializerUtil;
import java.util.UUID;

public class SerializedScenario implements I_Scenario{

    private final UUID scenarioUUID = UUID.randomUUID();
    private final String scenarioNameDutch;
    private final String scenarioNameEnglish;
    private final String scenarioInfoDutch;
    private final String scenarioInfoEnglish;

    private final String serializedEngineJSON;

    //Default constructor
    public SerializedScenario(String scenarioNameDutch, String scenarioNameEnglish, String scenarioInfoDutch, String scenarioInfoEnglish, String serializedEngineJSON){
        if(scenarioNameDutch == null || scenarioNameDutch.isEmpty() || scenarioNameEnglish == null || scenarioNameEnglish.isEmpty()){
            throw new RuntimeException("Can not create a scenario without specifying the name (in both NL and EN).");
        }
        if(serializedEngineJSON == null || serializedEngineJSON.isEmpty()){
            throw new RuntimeException("Can not create a serialized scenario without passing the serialized Engine.");
        }
        this.scenarioNameDutch = scenarioNameDutch;
        this.scenarioNameEnglish = scenarioNameEnglish;
        this.scenarioInfoDutch = scenarioInfoDutch;
        this.scenarioInfoEnglish = scenarioInfoEnglish;
        this.serializedEngineJSON = serializedEngineJSON;
    }


    public UUID getScenarioUUID(){
        return scenarioUUID;
    }
    public String getScenarioNameDutch(){
        return scenarioNameDutch;
    }
    public String getScenarioNameEnglish(){
        return scenarioNameEnglish;
    }
    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return scenarioInfoDutch;
    }
    public String getScenarioInfoEnglish(){
        return scenarioInfoEnglish;
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        EnergyModel deserialized = SerializerUtil.deserialize(serializedEngineJSON, EnergyModel.class);
        // Triple-keyed map of Class objects; not expressible as JSON, so it is carried over from the live model.
        deserialized.c_defaultHeatingStrategies = energyModel.c_defaultHeatingStrategies;
        // Open CSV readers, left out of the save rather than embedding three files in every scenario.
        deserialized.p_truckTripsCsv = energyModel.p_truckTripsCsv;
        deserialized.p_householdTripsCsv = energyModel.p_householdTripsCsv;
        deserialized.p_cookingPatternCsv = energyModel.p_cookingPatternCsv;
        // Rebuilds the live DataSets / FlowsMaps that are deliberately left out of the save.
        deserialized.f_startAfterDeserialisation();
        return deserialized;
    }

}
