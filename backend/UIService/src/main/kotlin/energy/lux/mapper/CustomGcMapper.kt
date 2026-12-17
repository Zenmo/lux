package energy.lux.mapper

import energy.lux.dto.CustomGcControl
import energy.lux.dto.CustomGcSettings
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.customsolarfarmsettings.CustomSolarfarmCapacitySlider
import energy.lux.uiservices.inputs.ElectricityInputs
import energy.lux.uiservices.inputs.InputDef
import energy.lux.uiservices.inputs.InputType

/**
 * Builds the settings of one drawn asset (`GET /custom-gc`) from the drawn-asset settings in [ElectricityInputs].
 *
 * Layout only, as [CompanyMapper] is for the company screen: labels, info texts, bounds and values come from
 * the definitions, read from the model on every call.
 */
object CustomGcMapper {

    fun toSettings(em: EnergyModel, gc: GridConnection, electricity: ElectricityInputs): CustomGcSettings {
        val kind = CustomGcUtil.kindOf(gc)
        val gcs = listOf(gc)
        val readouts = LinkedHashMap<String, Double>()
        if (kind == OL_GISObjectType.SOLARFARM) {
            readouts["area_ha"] = CustomGcUtil.solarfarmArea_ha(gc)
            readouts["installedCapacity_kW"] = CustomSolarfarmCapacitySlider.capacity_kW(gc)
        }
        return CustomGcSettings(
            id = gc.p_gridConnectionID,
            kind = kind.toString(),
            name = CustomGcUtil.annotationOf(gc),
            gridNodeId = gc.p_parentNodeElectricID,
            readouts = readouts,
            controls = electricity.customGcInputsOf(kind)
                .filter { it.shown()?.read(em, gcs) != false }
                .map { fromDef(it, em, gcs) },
        )
    }

    private fun fromDef(d: InputDef, em: EnergyModel, gcs: List<GridConnection>): CustomGcControl {
        val liveRange = d.range()?.read(em, gcs)
        val min = liveRange?.get(0) ?: d.min()
        val raw = d.reader().read(em, gcs)
        return CustomGcControl(
            id = d.id(),
            labelDutch = d.labelDutch(),
            labelEnglish = d.labelEnglish(),
            kind = d.kind().toString(),
            unit = d.unit() ?: "",
            min = min,
            max = if (d.kind() == InputType.ENUM) d.options().size - 1.0 else liveRange?.get(1) ?: d.max(),
            step = d.step(),
            value = if (raw.isFinite()) raw else min,
            options = d.options() ?: emptyList(),
            infoDutch = d.infoDutch(),
            infoEnglish = d.infoEnglish(),
        )
    }
}
