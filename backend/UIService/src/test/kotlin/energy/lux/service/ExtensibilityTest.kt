package energy.lux.service

import energy.lux.client.LuxClient
import energy.lux.dto.AssetDataResult
import energy.lux.dto.BuildingAssetData
import energy.lux.dto.GridConnectionAssetData
import energy.lux.dto.GridNodeAssetData
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.server.createHandler
import energy.lux.server.createServer
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.serialization.Serializable
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExtensibilityTest {

    @Serializable
    data class MyAssetDataResult(
        override val buildings: List<BuildingAssetData> = emptyList(),
        override val gridConnections: List<GridConnectionAssetData> = emptyList(),
        override val gridNodes: List<GridNodeAssetData> = emptyList(),
        val numberOfTrees: Int,
    ) : AssetDataResult()

    class MyEnergySimulationService(
        energyModel: EnergyModel,
    ) : SimulationSession(
        energyModel,
        InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
        "businesspark",
        "test",
    ) {
        override fun getAssetData(): MyAssetDataResult {
            val base = super.getAssetData()
            return MyAssetDataResult(
                buildings = base.buildings,
                gridConnections = base.gridConnections,
                gridNodes = base.gridNodes,
                numberOfTrees = 42,
            )
        }
    }

    class MyAssetDataClient(
        baseUrl: String,
    ) : LuxClient<MyAssetDataResult>(MyAssetDataResult.serializer(), baseUrl)

    @Test
    fun extraFieldIsSerialized() {
        val session = MyEnergySimulationService(EnergyModel())
        val handler = createHandler(testSessionService(session.em, session = session))
        val response = handler(Request(GET, "/asset-data?dataset=businesspark"))
        assertEquals(OK, response.status)
        val decoded = dtoJson.decodeFromString(MyAssetDataResult.serializer(), response.bodyString())
        assertEquals(42, decoded.numberOfTrees)
    }

    @Test
    fun extraFieldSurvivesTheClientRoundTrip() {
        val session = MyEnergySimulationService(EnergyModel())
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = MyAssetDataClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchAssetData("businesspark") }
            assertEquals(42, result.numberOfTrees)
        } finally {
            client.close()
            server.stop()
        }
    }
}

private fun <T> await(block: suspend () -> T): T {
    val latch = CountDownLatch(1)
    var outcome: Result<T>? = null
    block.startCoroutine(object : Continuation<T> {
        override val context = EmptyCoroutineContext
        override fun resumeWith(result: Result<T>) {
            outcome = result
            latch.countDown()
        }
    })
    check(latch.await(30, TimeUnit.SECONDS)) { "timed out waiting for client" }
    return outcome!!.getOrThrow()
}
