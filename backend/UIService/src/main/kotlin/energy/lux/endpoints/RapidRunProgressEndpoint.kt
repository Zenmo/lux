package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * How far the rapid run is (`GET /rapid-run/progress?dataset=...`): 0 to 1, or `null` when none is going.
 */
class RapidRunProgressEndpoint : SessionSpecificEndpoint {
    override val route = "/rapid-run/progress" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        Response(OK).body(simulationSession.rapidRunProgress_fr.toString())
}
