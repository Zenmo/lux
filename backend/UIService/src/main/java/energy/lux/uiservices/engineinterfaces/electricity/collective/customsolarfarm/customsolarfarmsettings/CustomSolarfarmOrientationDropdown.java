package energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.EAProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomSolarfarmOrientationDropdown implements I_InputDefImplementation {
    public static final String ID = "customGCSolarfarmPVOrientation";

    private static final List<String> OPTIONS = List.of("Zuid (35°)", "Oost/West (15°)");

    @Override
    public String getDutchDescription() {
        return "Hiermee kies je hoe de zonnepanelen van dit zonnepark zijn opgesteld. "
                + "Panelen op het zuiden wekken het meeste op rond het middaguur. "
                + "Bij een oost-westopstelling is de opwek meer over de dag verspreid. "
                + "Het geïnstalleerde vermogen blijft gelijk.";
    }

    @Override
    public String getEnglishDescription() {
        return "Here you choose how the solar panels of this solar park are placed. "
                + "South-facing panels produce most around midday. "
                + "An east-west layout spreads production more over the day. "
                + "The installed capacity stays the same.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Oriëntatie",
                "Orientation",
                OL_GISObjectType.SOLARFARM.toString(),
                0,
                InputType.ENUM,
                (m, gcs) -> orientationIndex(m, getSingle(gcs)),
                (m, v, gcs) -> setOrientation(m, getSingle(gcs), (int) v),
                OPTIONS
        );
    }

    public static int orientationIndex(EnergyModel em, GridConnection gc) {
        EAProduction pv = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv != null && pv.getProfilePointer() == em.pvProduction15DegreesEastWestProfilePointer_fr) {
            return 1;
        }
        return 0; // south, also when the profile matches neither
    }

    // Effect
    public static void setOrientation(EnergyModel em, GridConnection gc, int index) {
        EAProduction pv = CustomGcUtil.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null || index < 0 || index >= OPTIONS.size()) {
            return;
        }
        boolean south = index == 0;
        double installedCapacity_kW = pv.getCapacityElectric_kW();
        pv.removeEnergyAsset();
        new EAProduction(
                gc,
                OL_EnergyAssetType.PHOTOVOLTAIC,
                "Custom PV",
                OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW,
                em.timeParameters,
                south ? em.pvProduction35DegreesSouthProfilePointer_fr : em.pvProduction15DegreesEastWestProfilePointer_fr
        );
        gc.scenarioMetaData.pvOrientation = south ? OL_PVOrientation.SOUTH : OL_PVOrientation.EASTWEST;
    }
}
