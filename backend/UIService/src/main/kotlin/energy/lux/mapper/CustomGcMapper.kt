package energy.lux.mapper

import energy.lux.dto.CustomGcControl
import energy.lux.dto.CustomGcKindRule
import energy.lux.dto.CustomGcReadout
import energy.lux.dto.CustomGcSettings
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.CustomGridConnections
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.inputs.CustomGcInputs
import energy.lux.uiservices.inputs.InputDef

/**
 * Builds what the interface needs to draw a solar park, wind park or battery on the map and to show its
 * settings.
 *
 * Layout only, like [CompanyMapper]: every value, range and readout comes from the engine, through the settings
 * in [CustomGcInputs] or straight from [CustomGridConnections].
 */
object CustomGcMapper {

    /** Which kinds can be drawn, and whether each is drawn as an area or placed with one click. */
    fun rules(): List<CustomGcKindRule> =
        CustomGridConnections.Kind.entries.map { CustomGcKindRule(kind = it.name, area = it.isDrawnAsArea) }

    /** The settings page of one drawn connection, as the model has it now. */
    fun settings(inputs: CustomGcInputs, em: EnergyModel, gc: GridConnection): CustomGcSettings {
        val kind = CustomGridConnections.kindOf(gc)
            ?: throw IllegalArgumentException("not a custom energy asset: ${gc.p_gridConnectionID}")
        val gcs = listOf(gc)
        return CustomGcSettings(
            id = gc.p_gridConnectionID,
            kind = kind.name,
            name = CustomGridConnections.nameOf(gc),
            gridNodeId = gc.p_parentNodeElectricID,
            readouts = readouts(gc, kind),
            controls = inputs.inputsOf(kind)
                .filter { inputs.isShown(em, kind, it, gc) }
                .map { control(it, em, gcs) },
            hasResults = CustomGridConnections.hasResults(gc),
        )
    }

    /** A solar park shows the size of its area and its panel power. The other two show nothing extra. */
    private fun readouts(gc: GridConnection, kind: CustomGridConnections.Kind): List<CustomGcReadout> =
        when (kind) {
            CustomGridConnections.Kind.SOLARFARM -> listOf(
                CustomGcReadout(id = "area", value = CustomGridConnections.area_ha(gc), unit = "ha", decimals = 1),
                CustomGcReadout(
                    id = "installed",
                    value = CustomGridConnections.solarPower_kW(gc),
                    unit = "kW",
                    decimals = 0,
                ),
            )
            else -> emptyList()
        }

    /**
     * One setting, off its definition. As in [CatalogMapper], the bounds come from the range reader when there is
     * one, and a reader that cannot produce a finite number falls back to the declared default.
     */
    private fun control(d: InputDef, em: EnergyModel, gcs: List<GridConnection>): CustomGcControl {
        val liveRange = d.range()?.read(em, gcs)
        val raw = d.reader()?.read(em, gcs) ?: Double.NaN
        return CustomGcControl(
            id = d.id(),
            label = d.label(),
            kind = d.kind().name,
            unit = d.unit() ?: "",
            min = liveRange?.get(0) ?: d.min(),
            max = liveRange?.get(1) ?: d.max(),
            step = d.step(),
            value = if (raw.isFinite()) raw else d.defaultValue(),
            options = d.options() ?: emptyList(),
        )
    }
}
