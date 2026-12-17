package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.CustomCoop;
import energy.lux.uiservices.serialization.SerializerUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class SerializedScenario implements I_Scenario {
    private final UUID scenarioUUID;
    private final String scenarioNameDutch;
    private final String scenarioNameEnglish;
    private final String scenarioInfoDutch;
    private final String scenarioInfoEnglish;
    private final Supplier<String> serializedEngineJSON;

    //Default constructor
    public SerializedScenario(
            String scenarioNameDutch,
            String scenarioNameEnglish,
            String scenarioInfoDutch,
            String scenarioInfoEnglish,
            String serializedEngineJSON
    ) {
        this(
                UUID.randomUUID(),
                scenarioNameDutch,
                scenarioNameEnglish,
                scenarioInfoDutch,
                scenarioInfoEnglish,
                serializedEngineJSON
        );
    }

    public SerializedScenario(
            UUID scenarioUUID,
            String scenarioNameDutch,
            String scenarioNameEnglish,
            String scenarioInfoDutch,
            String scenarioInfoEnglish,
            String serializedEngineJSON
    ) {
        this(
                scenarioUUID,
                scenarioNameDutch,
                scenarioNameEnglish,
                scenarioInfoDutch,
                scenarioInfoEnglish,
                supplierOf(serializedEngineJSON)
        );
    }

    private static Supplier<String> supplierOf(String serializedEngineJSON) {
        if (serializedEngineJSON == null || serializedEngineJSON.isEmpty()) {
            throw new RuntimeException("Can not create a serialized scenario without passing the serialized Engine.");
        }
        return () -> serializedEngineJSON;
    }

    /**
     * Ask {@code serializedEngineJSON} for the engine only when the scenario is applied. A scenario a user saved
     * in Uplux is downloaded when they pick it, not when the model starts.
     */
    public SerializedScenario(
            UUID scenarioUUID,
            String scenarioNameDutch,
            String scenarioNameEnglish,
            String scenarioInfoDutch,
            String scenarioInfoEnglish,
            Supplier<String> serializedEngineJSON
    ) {
        if (scenarioUUID == null) {
            throw new RuntimeException("Can not create a scenario without an UUID.");
        }
        if (scenarioNameDutch == null
                || scenarioNameDutch.isEmpty()
                || scenarioNameEnglish == null
                || scenarioNameEnglish.isEmpty()) {
            throw new RuntimeException("Can not create a scenario without specifying the name (in both NL and EN).");
        }
        this.scenarioUUID = scenarioUUID;
        this.scenarioNameDutch = scenarioNameDutch;
        this.scenarioNameEnglish = scenarioNameEnglish;
        this.scenarioInfoDutch = scenarioInfoDutch;
        this.scenarioInfoEnglish = scenarioInfoEnglish;
        this.serializedEngineJSON = serializedEngineJSON;
    }

    public UUID getScenarioUUID() {
        return scenarioUUID;
    }

    public String getScenarioNameDutch() {
        return scenarioNameDutch;
    }

    public String getScenarioNameEnglish() {
        return scenarioNameEnglish;
    }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch() {
        return scenarioInfoDutch;
    }

    public String getScenarioInfoEnglish() {
        return scenarioInfoEnglish;
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        EnergyModel deserialized = SerializerUtil.deserialize(serializedEngineJSON.get(), EnergyModel.class);
        // Triple-keyed map of Class objects; not expressible as JSON, so it is carried over from the live model.
        deserialized.c_defaultHeatingStrategies = energyModel.c_defaultHeatingStrategies;
        // Open CSV readers, left out of the save rather than embedding three files in every scenario.
        deserialized.p_truckTripsCsv = energyModel.p_truckTripsCsv;
        deserialized.p_householdTripsCsv = energyModel.p_householdTripsCsv;
        deserialized.p_cookingPatternCsv = energyModel.p_cookingPatternCsv;
        // Rebuilds the live DataSets / FlowsMaps that are deliberately left out of the save.
        deserialized.f_startAfterDeserialisation();
        f_carryRapidRunDataOver(energyModel, deserialized);
        f_carryCustomCoopOver(energyModel, deserialized);
        return deserialized;
    }

    private static EnergyCoop f_findCustomCoop(EnergyModel model) {
        for (EnergyCoop coop : model.pop_energyCoops) {
            if (CustomCoop.ACTOR_ID.equals(coop.p_actorID)) {
                return coop;
            }
        }
        return null;
    }

    private static void f_carryCustomCoopOver(EnergyModel previousModel, EnergyModel deserialized) {
        EnergyCoop savedCoop = f_findCustomCoop(deserialized);
        // A scenario is saved with the coop of whatever was selected at the time, a filter or a building. The
        // interface does not bring that selection back with the scenario, so its coop goes. A hub's stays, as before.
        if (savedCoop != null && !CustomCoop.isEnergyHub(savedCoop)) {
            deserialized.f_removeEnergyCoop(savedCoop, deserialized.p_timeParameters, deserialized.p_timeVariables);
            deserialized.c_actors.remove(savedCoop);
            savedCoop = null;
        }
        EnergyCoop previousCoop = f_findCustomCoop(previousModel);
        if (previousCoop == null || savedCoop != null) {
            return;
        }
        Map<String, GridConnection> deserializedByUid = new HashMap<>();
        for (GridConnection GC : deserialized.f_getAllGridConnections()) {
            deserializedByUid.put(GC.p_uid, GC);
        }
        ArrayList<GridConnection> members = new ArrayList<>();
        for (GridConnection previousGC : previousCoop.c_memberGridConnections) {
            GridConnection GC = deserializedByUid.get(previousGC.p_uid);
            if (GC != null) {
                members.add(GC);
            }
        }
        if (members.isEmpty()) {
            return;
        }
        // The same coop on the new model, so it keeps the id the interface knows it by.
        deserialized.f_addEnergyCoop(members, deserialized.p_timeParameters, CustomCoop.ACTOR_ID, previousCoop.p_uid);
    }

    /**
     * Hand the results of the model being replaced to the one replacing it, so the run that follows has
     * something to compare against: {@code f_runRapidSimulation} rotates {@code v_rapidRunData} into
     * {@code v_previousRunData} before it computes, so what is copied here becomes "the picture before this
     * scenario". {@code v_originalRapidRunData} rides along unrotated.
     *
     * <p>Paired on {@code p_uid} and driven by the connections of the NEW model, so a connection the snapshot
     * does not carry — one drawn after the load, say — is simply not matched. The references are shared rather
     * than copied, which is safe: a run replaces {@code v_rapidRunData} with a fresh object instead of writing
     * into the old one, and the model handed in here is on its way out.
     *
     * <p>Results remember whose results they are. Handed over unchanged, they would still name the connection
     * of the old model, and through it keep the whole old model in memory: one more model for every scenario
     * picked. So the results are made to belong to the new model first.
     */
    private static void f_carryRapidRunDataOver(EnergyModel previousModel, EnergyModel deserialized) {
        Map<String, GridConnection> previousByUid = new HashMap<>();
        for (GridConnection previousGC : previousModel.f_getAllGridConnections()) {
            previousByUid.put(previousGC.p_uid, previousGC);
        }
        for (GridConnection GC : deserialized.f_getAllGridConnections()) {
            GridConnection previousGC = previousByUid.get(GC.p_uid);
            if (previousGC == null) {
                continue;
            }
            GC.v_rapidRunData = previousGC.v_rapidRunData;
            if (GC.v_rapidRunData != null) {
                GC.v_rapidRunData.setParentAgent(GC);
            }

            GC.v_originalRapidRunData = previousGC.v_originalRapidRunData;
            if (GC.v_originalRapidRunData != null) {
                GC.v_originalRapidRunData.setParentAgent(GC);
            }
        }
        deserialized.v_rapidRunData = previousModel.v_rapidRunData;
        if (deserialized.v_rapidRunData != null) {
            deserialized.v_rapidRunData.setParentAgent(deserialized);
        }
    }
}
