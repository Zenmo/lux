package energy.lux.endpoints

import energy.lux.service.EsdlExportNotAllowedException
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.Body
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.FORBIDDEN
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind
import java.nio.ByteBuffer

/**
 * The model and the results of its last simulated year as an ESDL file. The year results are those of the last run:
 * the screen asks the user to run the year first when its settings changed since. A public version, or a model with
 * companies whose data is hidden, gets no file.
 */
class EsdlExportGetEndpoint : SessionSpecificEndpoint {
    override val route = "/esdl-export" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response =
        try {
            val file = simulationSession.createEsdlExport()
            val fileName = simulationSession.dataset.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".esdl"
            Response(OK)
                .header("Content-Type", "application/xml")
                .header("Content-Disposition", "attachment; filename=\"$fileName\"")
                .body(Body(ByteBuffer.wrap(file)))
        } catch (e: EsdlExportNotAllowedException) {
            Response(FORBIDDEN).body(error(e))
        } catch (e: IllegalStateException) {
            // The file would not add up to the model: no file rather than a wrong one
            Response(INTERNAL_SERVER_ERROR).body(error(e))
        }

    private fun error(e: Exception): String = """{"error":${Json.encodeToString(e.message)}}"""
}
