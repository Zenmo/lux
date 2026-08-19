package energy.lux.endpoints

import energy.lux.dto.Dataset
import energy.lux.dto.DatasetList
import energy.lux.service.SessionRegistry
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.PathMethod
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind
import org.http4k.routing.routes

class DatasetsEndpoint(
    private val sessions: SessionRegistry,
) {
    val route: RoutingHttpHandler = "/datasets" bind GET to ::handle

    fun handle(@Suppress("UNUSED_PARAMETER") request: Request): Response {
        val body = DatasetList(
            datasets = sessions.listDatasets().map { Dataset(it.id, it.label) },
        )
        return Response(OK).body(Json.encodeToString(DatasetList.serializer(), body))
    }
}
