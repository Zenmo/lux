package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.serialization.SerializerUtil;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class ScenarioCurrent extends SerializedScenario {

    public static final UUID SCENARIO_CURRENT_UUID = UUID.nameUUIDFromBytes("lux.scenario.current".getBytes(StandardCharsets.UTF_8));

    public ScenarioCurrent(EnergyModel energyModel) {
        String scenarioNameDutch =   "Huidige situatie";
        String scenarioNameEnglish = "Current situation";

        String scenarioInfoDutch =  "Het huidige scenario bevat de energie dynamieken van dit moment. " +
                                    "Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische " +
                                    "voertuigen per buurt, de energie consumptie profielen van bedrijven " +
                                    "en de huidige gasconsumptie voor verwarming.";

        String scenarioInfoEnglish =    "The current scenario reflects the energy dynamics of this moment. " +
                                        "This includes, among other things, the existing solar panels, " +
                                        "the number of electric vehicles per neighbourhood, the energy " +
                                        "consumption profiles of businesses and the current gas consumption for heating.";
        String serializedEngineJSON = SerializerUtil.serialize(energyModel);

        super(SCENARIO_CURRENT_UUID, scenarioNameDutch, scenarioNameEnglish, scenarioInfoDutch, scenarioInfoEnglish, serializedEngineJSON);
    }
}
