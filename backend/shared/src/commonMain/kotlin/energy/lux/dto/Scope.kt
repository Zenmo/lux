package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
enum class ScopeType {
    gc,
    node,
}
