package energy.lux.uplux

import io.minio.MinioClient
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.Instant
import java.util.UUID

/**
 * Keeps a user's scenarios in memory instead of in MinIO. It lives in Uplux's package because the constructor of
 * [UserScenarioRepository] is not public.
 */
class InMemoryUserScenarioRepository(
    userId: UUID = UUID.randomUUID(),
    modelName: String = "businesspark",
) : UserScenarioRepository(unusedMinioClient, "user-scenarios", modelName, userId) {
    private val contentById = mutableMapOf<String, ByteArray>()
    private val summaryById = mutableMapOf<String, ScenarioSummary>()

    override fun listUserScenarios(): List<ScenarioSummary> = summaryById.values.toList()

    override fun fetchUserScenarioContent(id: String): InputStream = ByteArrayInputStream(contentById.getValue(id))

    override fun saveUserScenario(name: String, content: InputStream): ScenarioSummary {
        val id = scenarioNameToObjectKey(name)
        contentById[id] = content.readAllBytes()
        summaryById[id] = ScenarioSummary.builder().id(id).name(name).createdAt(Instant.now()).build()
        return summaryById.getValue(id)
    }
}

/** The repository needs a client, but this one only answers from memory. */
private val unusedMinioClient: MinioClient =
    MinioClient.builder().endpoint("http://127.0.0.1:1").credentials("test", "test").build()
