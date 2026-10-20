package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.ElectricityInputsFactory
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputType
import energy.lux.uiservices.inputs.MainInterfaceInputsFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class InputFactoryExtensibilityTest {

    class MyElectricityInputsFactory(private val extraSliderId: String) : ElectricityInputsFactory() {
        override fun createGCProductionAndGridBatteryInputObjects(): MutableList<InputDef> {
            val inputs = super.createGCProductionAndGridBatteryInputObjects()
            inputs.add(
                InputDef(
                    extraSliderId, "Eigen slider", "Own slider", "el_collective", 0.0, 1.0, 1.0, 0.0, "",
                    InputType.SLIDER, InputDef.Reader { _, _ -> 0.0 }, InputDef.Effect { _, _, _ -> }, null,
                ),
            )
            return inputs
        }
    }

    @Test
    fun aProjectSubclassOfAnInputFactoryReplacesTheDefaultOne() {
        val catalog = InputCatalogFactory.builder()
            .project(ProjectSettings.builder().build())
            .mainInterfaceInputs(
                MainInterfaceInputsFactory.builder().electricityInputs(MyElectricityInputsFactory("sl_own")).build(),
            )
            .build()
            .createInputCatalog(EnergyModel())

        assertEquals(1, catalog.inputObjects.count { it.id() == "sl_own" })
        assertEquals(1, catalog.mainInterface().electricity().inputObjects.count { it.id() == "sl_own" })
    }
}
