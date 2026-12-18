package energy.lux.inputs

import kotlin.js.JsExport

/** Ids of the buttons that add and remove the assets a user draws on the map, shared so the screen knows what a
 *  click on each one starts. */
@JsExport
object CustomGcButtonIds {
    const val ADD_SOLARFARM = "customGCSolarfarmAdd"
    const val ADD_WINDFARM = "customGCWindfarmAdd"
    const val ADD_BATTERY = "customGCGridBatteryAdd"
    const val REMOVE = "customGCRemove"
    const val REMOVE_ALL = "customGCRemoveAll"
}
