package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Which part of the model a live-data stream encompasses.
 */
@JsExport
@Serializable
sealed interface LiveDataScope {
    /**
     * The whole area — the only scope without an id.
     *
     * A class rather than a `data object`: Kotlin/JS cannot export an object nested in an exported interface.
     */
    @Serializable
    @SerialName(MODEL)
    class Model : LiveDataScope {
        override fun equals(other: Any?): Boolean = other is Model
        override fun hashCode(): Int = MODEL.hashCode()
        override fun toString(): String = "Model"
    }

    @Serializable
    @SerialName(GC)
    data class GridConnectionScope(val gridConnectionId: String) : LiveDataScope

    @Serializable
    @SerialName(COOP)
    data class CoopScope(val coopId: String) : LiveDataScope

    @Serializable
    @SerialName(NODE)
    data class GridNodeScope(val gridNodeId: String) : LiveDataScope

    companion object {
        const val MODEL = "model"
        const val GC = "gc"
        const val COOP = "coop"
        const val NODE = "node"
    }
}

/**
 * Which side of a carrier flow a series shows.
 *
 * `NET_LOAD` is the signed net flow: positive is taken from the grid, negative is fed in.
 * `CONSUMPTION` and `PRODUCTION` are non-negative magnitudes.
 * `IMPORT` and `EXPORT` are the two parts of the net flow as non-negative magnitudes: what is taken in and what
 * is sent out.
 */
@JsExport
@Serializable
enum class Direction {
    NET_LOAD,
    CONSUMPTION,
    PRODUCTION,
    IMPORT,
    EXPORT,
}
