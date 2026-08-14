package energy.lux.endpoints

import energy.lux.service.ModelSession
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.routing.PathMethod

interface SessionSpecificEndpoint {
    val route: PathMethod
    fun handle(simulationSession: ModelSession, request: Request): Response
}
