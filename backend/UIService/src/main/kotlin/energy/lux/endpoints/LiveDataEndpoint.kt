package energy.lux.endpoints

import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.service.SimulationSession
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.routing.bind
import org.http4k.sse.SseMessage
import org.http4k.sse.SseResponse

/**
 * The live simulation as a stream (`GET /live/data?dataset=...`), one `live-data` event per tick.
 *
 * ```
 * /live/data?scope=ENERGY_MODEL&direction=DELIVERY                 one summed series per direction
 * /live/data?scope=ENERGY_MODEL&direction=DELIVERY&groupByEnergyCarrier=true
 *                                                                  one series per carrier
 * /live/data?scope=ENERGY_MODEL&assetFlowCategory=pvProductionElectric_kW
 *                                                                  one series per category
 * ```
 *
 * `scope` is required; `id` names the connection, coop or node (slices 3-5). `direction`,
 * `energyCarrier` and `assetFlowCategory` repeat. At least one `direction` or `assetFlowCategory`
 * is required. `energyCarrier` absent means every active carrier; `groupByEnergyCarrier=false` sums
 * them into one series per direction, and `groupByAssetFlowCategory=false` sums the categories into
 * one. `fromDateTime` is where the first event starts; without it the first event holds only the
 * latest point.
 *
 * Errors come back as plain HTTP responses before the stream starts: 400 for a malformed request,
 * 404 for a scope this server does not stream (yet). Once connected, an unrecoverable error closes
 * the stream instead.
 */
class LiveDataEndpoint : SessionSpecificSseEndpoint {
    override val route = "/live/data" bind GET

    override fun handle(session: SimulationSession, request: Request): SseResponse {
        val liveRequest = try {
            parseLiveDataRequest(request)
        } catch (e: IllegalArgumentException) {
            System.err.println("[LiveDataEndpoint] bad live-data request: ${e.message}")
            return sseError(BAD_REQUEST)
        }
        val flow = try {
            session.liveData(liveRequest)
        } catch (e: IllegalArgumentException) {
            System.err.println("[LiveDataEndpoint] unknown live-data scope: ${e.message}")
            return sseError(NOT_FOUND)
        }
        return SseResponse(headers = sseCorsHeaders) { sse ->
            val collecting = scope.launch {
                try {
                    flow.collect { event -> sse.send(SseMessage.Event("live-data", event.toJsonString())) }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (e is java.io.IOException) {
                        // The client went away: quiet close, not a failure.
                        sse.close()
                    } else {
                        System.err.println("[LiveDataEndpoint] stream failed, closing it")
                        e.printStackTrace()
                        sse.close()
                    }
                }
            }
            sse.onClose { collecting.cancel() }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

internal fun parseLiveDataRequest(request: Request): LiveDataRequest {
    val scope = request.query("scope")?.let {
        try {
            LiveDataScope.valueOf(it)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("unknown scope: $it")
        }
    } ?: throw IllegalArgumentException("missing scope parameter")
    val id = request.query("id")
    if (scope != LiveDataScope.ENERGY_MODEL && id.isNullOrBlank()) {
        throw IllegalArgumentException("$scope needs an id parameter")
    }
    val directions = repeated(request, "direction", Direction::valueOf)
    val energyCarriers = repeated(request, "energyCarrier", EnergyCarrier::valueOf).ifEmpty { null }
    val assetFlowCategories = repeated(request, "assetFlowCategory", AssetFlowCategory::valueOf)
    if (directions.isEmpty() && assetFlowCategories.isEmpty()) {
        throw IllegalArgumentException("a live-data request needs direction or assetFlowCategory parameters")
    }
    return LiveDataRequest(
        scope = scope,
        id = id,
        directions = directions,
        energyCarriers = energyCarriers,
        groupByEnergyCarrier = flag(request, "groupByEnergyCarrier", false),
        assetFlowCategories = assetFlowCategories,
        groupByAssetFlowCategory = flag(request, "groupByAssetFlowCategory", true),
        fromDateTime = request.query("fromDateTime")?.let {
            try {
                Instant.parse(it)
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("unknown fromDateTime: $it")
            }
        },
    )
}

private fun <T> repeated(request: Request, name: String, valueOf: (String) -> T): Set<T> =
    request.queries(name).mapTo(LinkedHashSet()) {
        if (it == null) throw IllegalArgumentException("missing value for $name parameter")
        try {
            valueOf(it)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("unknown $name: $it")
        }
    }

private fun flag(request: Request, name: String, default: Boolean): Boolean {
    val raw = request.query(name) ?: return default
    return raw.toBooleanStrictOrNull() ?: throw IllegalArgumentException("unknown $name: $raw")
}
