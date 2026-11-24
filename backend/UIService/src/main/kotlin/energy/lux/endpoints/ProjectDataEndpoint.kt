package energy.lux.endpoints

import energy.lux.engine.EnergyModel
import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind
import org.http4k.routing.path
import tools.jackson.databind.json.JsonMapper

/**
 * A document of a project's own, read from the model: what only this project's model holds, and what
 * [ResultsDataEndpoint] therefore has no place for. The sessions of a charging station, for example.
 *
 * What [read] hands back is served as JSON as it stands: a record, or any object whose getters say what it
 * holds. A project needs no JSON library of its own for it.
 */
fun interface ProjectDocument {
    fun read(energyModel: EnergyModel): Any
}

/**
 * `GET /project-data/{name}?dataset=…`: one of the documents a project gave when it started the server, see
 * [energy.lux.server.startApiServer].
 *
 * The shared DTOs describe what every LUX model has. A project whose model has more, and that draws it in
 * charts of its own, names a document here and reads it in its frontend with `readProjectData`. The shape
 * of a document is between the project's backend and the project's frontend: this route only passes it on.
 *
 * The document is read and written out under the session's lock, like every other read of the model, so it
 * cannot change halfway.
 */
class ProjectDataEndpoint(private val documents: Map<String, ProjectDocument>) : SessionSpecificEndpoint {
    override val route = "/project-data/{name}" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val document = documents[request.path("name")]
            ?: return Response(NOT_FOUND).body("""{"error":"unknown project data"}""")
        val body = simulationSession.readModel { energyModel -> json.writeValueAsString(document.read(energyModel)) }
        return Response(OK).body(body)
    }

    private companion object {
        val json: JsonMapper = JsonMapper.builder().build()
    }
}
