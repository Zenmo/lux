package energy.lux.uiservices.engineinterfaces.heat.companyDashboard;

import com.anylogic.engine.Utilities;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatReductionIncreaseUtil;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CompanyHeatingSystemsRadioButton implements I_InputDefImplementation {
    public static final List<String> HEATING_LABELS =
            List.of("HR ketel aardgas", "Hybride warmtepomp", "Elek. warmtepomp", "Warmtenet", "Custom");

    private static final Map<OL_GridConnectionHeatingType, String> HEATING_LABELS_MAP = buildHeatingLabelsMap();

    private static final int HEATING_CUSTOM = 4;
    private static final String WHY_HEATING_CUSTOM =
            "\"Custom\" is geen optie die geselecteerd kan worden voor bedrijven. Deze optie is gereserveerd voor"
            + " bedrijven die ingeladen worden met verwarmingssystemen die niet onder bovenstaande opties vallen,"
            + " of een combinatie zijn van meerdere van deze opties. Zo'n verwarmingssysteem kan het model niet"
            + " opnieuw opbouwen, dus bij deze bedrijven kan het verwarmingssysteem niet aangepast worden.";

    @Override
    public String getDutchDescription() {
        return "Met deze knoppen kan het verwarmingssysteem van het bedrijf ingesteld worden. "
                + "De keuze 'custom' is gereserveerd voor bedrijven die ingeladen worden met een complex verwarmingssysteem. "
                + "Deze optie is niet beschikbaar voor andere bedrijven, en bij deze bedrijven kan het verwarmingssysteem "
                + "niet aangepast worden.";
    }

    @Override
    public String getEnglishDescription() {
        return "With these buttons the heating system of the company can be set. "
                + "The option 'custom' is reserved for companies that are loaded into the model with more complex systems. "
                + "This option is not available for other companies, and the heating system of these companies can not "
                + "be changed.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "rb_heatingTypePrivateUI",
                "Warmte",
                "Heating",
                "heat",
                HEATING_CUSTOM,
                InputType.ENUM,
                (m, gcs) -> companyHeatingTypeLabel(getSingle(gcs)),
                (m, v, gcs) -> setCompanyHeatingTypeFromLabelIndex(m, v, getSingle(gcs)),
                HEATING_LABELS,
                List.of(HEATING_CUSTOM),
                WHY_HEATING_CUSTOM
        ).withShown((m, gcs) -> hasHeatingOption(getSingle(gcs)));
    }

    // Reader
    public static double companyHeatingTypeLabel(GridConnection gc) {
        return HEATING_LABELS.indexOf(HEATING_LABELS_MAP.get(gc.getCurrentHeatingType()));
    }

    // Whether the company's heating is one of the options. A company without heating has nothing to choose here.
    private static boolean hasHeatingOption(GridConnection gc) {
        return HEATING_LABELS_MAP.containsKey(gc.getCurrentHeatingType());
    }

    // Effect
    public static void setCompanyHeatingTypeFromLabelIndex(EnergyModel em, double v, GridConnection gc) {
        if (!hasHeatingOption(gc)) {
            throw new IllegalArgumentException(
                    "Dit bedrijf heeft geen verwarming, dus er is geen verwarmingssysteem om te vervangen.");
        }
        if ((v % 1) != 0) {
            throw new IllegalArgumentException("value for setCompanyHeatingType should be an integer");
        }
        if (v > HEATING_LABELS.size()) {
            throw new IllegalArgumentException("value for setCompanyHeatingType can be at most " + HEATING_LABELS.size());
        }
        String heatingLabel = HEATING_LABELS.get((int)v);

        // Find the first GC HeatingType for the given heating label
        OL_GridConnectionHeatingType selectedHeatingType = HEATING_LABELS_MAP.entrySet().stream()
                .filter(e -> e.getValue().equals(heatingLabel))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();

        // A new heating system is sized on the company's heat demand, so a company without one keeps its heating.
        if (selectedHeatingType != gc.getCurrentHeatingType() && !HeatReductionIncreaseUtil.hasHeatDemand(gc)) {
            throw new IllegalArgumentException("Dit bedrijf heeft geen eigen warmtevraag in het model, dus er kan"
                    + " geen ander verwarmingssysteem gekozen worden.");
        }

        setCompanyHeatingType(em, gc, selectedHeatingType);
    }

    public static void setCompanyHeatingType(EnergyModel em, GridConnection gc, OL_GridConnectionHeatingType selectedHeatingType) {
        // Check if selected is not the same as previous, if not: continue with the setting of new heating type
        if (gc.getCurrentHeatingType() == selectedHeatingType) {
            return;
        }

        // Disconnect from heat grid if connected; scenarioMetaData.heatNodeID remains preserved.
        gc.disconnectFromHeatGridNode();

        // Remove existing heating asset(s)
        gc.removeAllHeatingAssets();

        double thermalCapacity_kW = peakHeatDemand_kW(gc);
        thermalCapacity_kW *= 2; // For now just make it always twice as high, to be able to support savings/additional consumption slider settings.

        addHeatAsset(em, gc, selectedHeatingType, thermalCapacity_kW);

        // Add a management for the chosen heating type
        gc.addHeatManagement(selectedHeatingType, false);
    }

    // Helper functions
    private static double peakHeatDemand_kW(GridConnection gc) {
        double heatDemand_kW = 0.0;

        // Find all heat demand consumption assets
        List<I_ProfileAsset> heatDemandAssets = findAll(gc.getAllProfileAssets(), j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT);

        if (heatDemandAssets.isEmpty()) {
            Utilities.traceln("No heating demand asset found for gc:" + gc.gridConnectionID);
        }

        // We add each individual peak, not taking simultaneousness into account
        for (I_ProfileAsset heatDemandAsset : heatDemandAssets) {
            heatDemand_kW += heatDemandAsset.getPeakConsumptionPower_kW();
        }

        return heatDemand_kW;
    }

    private static void addHeatAsset(EnergyModel em, GridConnection gc, OL_GridConnectionHeatingType heatingType, double maxHeatOutputPower_kW) {
        // General parameters
        TimeParameters timeParameters = em.timeParameters;
        double efficiency;
        double outputTemperature_degC;

        // Heatpump specific parameters
        double baseTemperature_degC = em.ambientTemperatureProfilePointer_degC.getCurrentValue();
        double capacityElectric_kW;
        OL_AmbientTempType ambientTempType;
        double sourceAssetHeatPower_kW = 0;
        double belowZeroHeatpumpEtaReductionFactor = 1;

        switch (heatingType) {
            case GAS_BURNER:
                efficiency = em.averageGCData.averageEfficiencyGasBurner_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureGasBurner_degC();
                new EAConversionGasBurner(gc, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                break;

            case HYBRID_HEATPUMP:
                // Add primary heating asset (heatpump)
                capacityElectric_kW = maxHeatOutputPower_kW / 3; // Contains a 'choice' for sizing.
                efficiency = em.averageGCData.averageEfficiencyHeatpump_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureHybridHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                new EAConversionHeatPump(gc, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);

                // Add secondary heating asset (gasburner)
                efficiency = em.averageGCData.averageEfficiencyGasBurner_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureGasBurner_degC();
                new EAConversionGasBurner(gc, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                break;

            case ELECTRIC_HEATPUMP:
                capacityElectric_kW = maxHeatOutputPower_kW;
                efficiency = em.averageGCData.averageEfficiencyHeatpump_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureElectricHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                new EAConversionHeatPump(gc, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                break;

            case HYDROGENBURNER:
                efficiency = em.averageGCData.averageEfficiencyHydrogenBurner_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureHydrogenBurner_degC();
                new EAConversionHydrogenBurner(gc, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                break;

            case DISTRICTHEAT:
                efficiency = em.averageGCData.averageEfficiencyDistrictHeatingDeliverySet_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureDistrictHeatingDeliverySet_degC();
                new EAConversionHeatDeliverySet(gc, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                HeatingSystemsUtil.connectToSliderHeatGrid(em, gc);
                break;

            case GAS_CHP:
                efficiency = em.averageGCData.averageEfficiencyCHPThermal_fr() + em.averageGCData.averageEfficiencyCHPElectric_fr();
                outputTemperature_degC = em.averageGCData.averageOutputTemperatureCHP_degC();
                double outputCapacityElectric_kW = (maxHeatOutputPower_kW / em.averageGCData.averageEfficiencyCHPThermal_fr()) * em.averageGCData.averageEfficiencyCHPElectric_fr();
                new EAConversionGasCHP(gc, outputCapacityElectric_kW, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                break;
        }
    }

    // Helper Functions
    private static Map<OL_GridConnectionHeatingType, String> buildHeatingLabelsMap() {
        Map<OL_GridConnectionHeatingType, String> map = new LinkedHashMap<>();
        map.put(OL_GridConnectionHeatingType.GAS_BURNER, HEATING_LABELS.get(0));
        map.put(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, HEATING_LABELS.get(1));
        map.put(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, HEATING_LABELS.get(2));
        map.put(OL_GridConnectionHeatingType.DISTRICTHEAT, HEATING_LABELS.get(3));
        map.put(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, HEATING_LABELS.get(3)); // Should this be custom as well?
        map.put(OL_GridConnectionHeatingType.GAS_CHP, HEATING_LABELS.get(4));
        map.put(OL_GridConnectionHeatingType.HYDROGENBURNER, HEATING_LABELS.get(4));
        map.put(OL_GridConnectionHeatingType.CUSTOM, HEATING_LABELS.get(4));
        return Collections.unmodifiableMap(map);
    }
}
