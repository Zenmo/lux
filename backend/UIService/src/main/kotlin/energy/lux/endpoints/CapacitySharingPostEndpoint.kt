package energy.lux.endpoints

import energy.lux.dto.CapacitySharingRefusal
import energy.lux.dto.CapacitySharingRefusalReason
import energy.lux.dto.CapacitySharingRequest
import energy.lux.dto.dtoJson
import energy.lux.service.CapacityCheckFailedException
import energy.lux.service.SimulationSession
import energy.lux.uiservices.capacitysharing.CapacitySharingEffects
import kotlinx.serialization.json.Json
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Status.Companion.UNPROCESSABLE_ENTITY
import org.http4k.routing.bind

/**
 * The hub configurator's ONE mutating action (`POST /capacity-sharing?dataset=...`).
 *
 * `{action:"create", ...}` checks the form fields and creates a contract plus one rapid run.
 * `{action:"clear"}` removes every contract. Unlike `POST /coop` this leaves state behind: a contract
 * is real capacity on both connections until it is cleared.
 *
 * When the engine rejects a request it keeps the source's own idiom and sentences, so the frontend can
 * show them as-is. A missing connection or one picked twice answers 400 with `kind:"guard"`. A failed
 * capacity check answers 422 with `kind:"capacity"`. Bad input answers 400 with no kind. A refusal the
 * screen knows also says which one it is (`reason`) and the values its sentence names, so the screen can
 * write that sentence in the chosen language.
 */
class CapacitySharingPostEndpoint : SessionSpecificEndpoint {
    override val route = "/capacity-sharing" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = try {
            val text = request.bodyString()
            if (text.isBlank()) CapacitySharingRequest()
            else dtoJson.decodeFromString(CapacitySharingRequest.serializer(), text)
        } catch (e: Exception) {
            return Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
        return try {
            val mutation = when (body.action) {
                "clear" -> simulationSession.clearCapacitySharingContracts()
                "create" -> simulationSession.createCapacitySharingContract(body)
                else -> throw IllegalArgumentException(
                    "unknown action: ${body.action} (use create|clear)"
                )
            }
            Response(OK).body(mutation.toJsonString())
        } catch (e: CapacityCheckFailedException) {
            Response(UNPROCESSABLE_ENTITY).body(
                CapacitySharingRefusal(
                    kind = "capacity",
                    error = e.message,
                    reason = e.reason,
                    sender = e.sender,
                    requested_kW = e.requested_kW,
                ).toJsonString()
            )
        } catch (e: CapacitySharingEffects.PickTwoException) {
            Response(BAD_REQUEST).body(
                CapacitySharingRefusal(
                    kind = "guard",
                    error = e.message,
                    reason = CapacitySharingRefusalReason.PICK_TWO,
                ).toJsonString()
            )
        } catch (e: IllegalStateException) {
            Response(BAD_REQUEST).body(
                """{"kind":"guard","error":${Json.encodeToString(e.message)}}"""
            )
        } catch (e: IllegalArgumentException) {
            Response(BAD_REQUEST).body("""{"error":${Json.encodeToString(e.message)}}""")
        }
    }
}
