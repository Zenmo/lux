package energy.lux.endpoints

import energy.lux.engine.EnergyModel
import energy.lux.service.SimulationSession
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind
import org.http4k.routing.path
import tools.jackson.databind.json.JsonMapper

/**
 * A calculation of a project's own on the model of a session, for what the app's one run of the model does
 * not answer: the same station on twenty other days, for example, to compare what comes out.
 *
 * [request] is the body of the request as it was sent, read from JSON into maps, lists, numbers and words. What
 * [calculate] hands back is served as JSON as it stands, like a [ProjectDocument]. A project needs no JSON
 * library of its own for either.
 *
 * A calculation may change the model and run it as often as it needs. It has to leave the model as it found
 * it, results included: the session goes on with that model afterwards, and nothing here puts it back.
 */
fun interface ProjectCalculation {
    fun calculate(energyModel: EnergyModel, request: Map<String, Any?>): Any
}

/**
 * `POST /project-calculation/{name}?dataset=…`: one of the calculations a project gave when it started the
 * server, see [energy.lux.server.startApiServer]. The body is a JSON object with what the calculation asks
 * for; an empty body is an empty request.
 *
 * The calculation runs under the session's lock, like every change of the model, so nothing reads the model
 * while it stands at the values of the calculation. A calculation of many runs holds the session that long: a
 * project that needs many splits them over requests, which also lets its screen say how far it is.
 */
class ProjectCalculationEndpoint(private val calculations: Map<String, ProjectCalculation>) : SessionSpecificEndpoint {
    override val route = "/project-calculation/{name}" bind POST

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val calculation = calculations[request.path("name")]
            ?: return Response(NOT_FOUND).body("""{"error":"unknown project calculation"}""")
        val sent = request.bodyString()
        @Suppress("UNCHECKED_CAST")
        val asked = if (sent.isBlank()) emptyMap() else json.readValue(sent, Map::class.java) as Map<String, Any?>
        val body = simulationSession.calculateOnModel { energyModel ->
            json.writeValueAsString(calculation.calculate(energyModel, asked))
        }
        return Response(OK).body(body)
    }

    private companion object {
        val json: JsonMapper = JsonMapper.builder().build()
    }
}
