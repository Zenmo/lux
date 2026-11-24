package energy.lux.uiservices.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_PBLParameters;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_GridConnectionInsulationLabel;
import energy.lux.engine.optionlists.OL_PBL_DwellingType;
import energy.lux.engine.optionlists.OL_PBL_OwnershipType;
import org.junit.jupiter.api.Test;

class SerializerUtilTest {

    @Test
    void pblParametersSurviveRoundTrip() {
        J_PBLParameters original = new J_PBLParameters(
                OL_PBL_DwellingType.TYPE_4,
                OL_PBL_OwnershipType.TYPE_2,
                OL_GridConnectionInsulationLabel.C,
                1.0156,
                0.9941
        );

        J_PBLParameters restored = SerializerUtil.deserialize(SerializerUtil.serialize(original), J_PBLParameters.class);

        assertNotNull(restored);
        assertEquals(OL_PBL_DwellingType.TYPE_4, restored.getDwellingType());
        assertEquals(OL_PBL_OwnershipType.TYPE_2, restored.getOwnershipType());
        assertEquals(OL_GridConnectionInsulationLabel.C, restored.getDefaultInsulationLabel());
        assertEquals(1.0156, restored.getLocalFactor(), 1e-12);
        assertEquals(0.9941, restored.getRegionalClimateCorrectionFactor(), 1e-12);
    }

    @Test
    void houseWithPblParametersSurvivesModelRoundTrip() {
        EnergyModel model = new EnergyModel();
        GCHouse house = model.add_Houses();
        house.p_gridConnectionID = "house-1";
        house.p_PBLParameters = new J_PBLParameters(
                OL_PBL_DwellingType.TYPE_5,
                OL_PBL_OwnershipType.TYPE_0,
                null,
                1.02,
                0.98
        );

        EnergyModel restored = SerializerUtil.deserialize(SerializerUtil.serialize(model), EnergyModel.class);

        assertEquals(1, restored.Houses.size());
        J_PBLParameters restoredParams = restored.Houses.get(0).p_PBLParameters;
        assertNotNull(restoredParams);
        assertEquals(OL_PBL_DwellingType.TYPE_5, restoredParams.getDwellingType());
        assertEquals(OL_PBL_OwnershipType.TYPE_0, restoredParams.getOwnershipType());
        assertNull(restoredParams.getDefaultInsulationLabel());
        assertEquals(1.02, restoredParams.getLocalFactor(), 1e-12);
        assertEquals(0.98, restoredParams.getRegionalClimateCorrectionFactor(), 1e-12);
    }
}
