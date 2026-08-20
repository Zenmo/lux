package energy.lux.uiservices

import energy.lux.client.DefaultLuxClient
import energy.lux.engine.EnergyModel
import energy.lux.loader.ProjectSettings
import energy.lux.server.createServer
import energy.lux.service.SessionRegistry
import energy.lux.service.testSessionService
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ClientRoundTripTest {

    @Test
    fun ktorClientFetchesSimulationResult() {
        val energyModel = EnergyModel()
        energyModel.v_totalEnergyConsumed_MWh = 10.0
        energyModel.v_totalEnergyProduced_MWh = 4.0
        val server = createServer(testSessionService(energyModel), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchSimulationResult() }
            assertEquals(10.0, result.totalEnergyConsumed_MWh)
            assertEquals(4.0, result.totalEnergyProduced_MWh)
        } finally {
            client.close()
            server.stop()
        }
    }

    @Test
    fun ktorClientFetchesDatasets() {
        val settings = ProjectSettings.builder().residential(false).build()
        val sessions = SessionRegistry(
            datasets = mapOf(
                "businesspark" to SessionRegistry.DatasetSpec(settings, "Bedrijventerrein") { error("unused") },
            ),
        )
        val server = createServer(sessions, 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchDatasets() }
            assertEquals(1, result.datasets.size)
            assertEquals("businesspark", result.datasets[0].id)
            assertEquals("Bedrijventerrein", result.datasets[0].label)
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
