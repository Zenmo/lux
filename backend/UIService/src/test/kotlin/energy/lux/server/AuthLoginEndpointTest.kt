package energy.lux.server

import  com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.Ed25519Signer
import com.nimbusds.jose.crypto.Ed25519Verifier
import com.nimbusds.jose.jwk.Curve
import com.nimbusds.jose.jwk.OctetKeyPair
import com.nimbusds.jose.jwk.gen.OctetKeyPairGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import energy.lux.endpoints.AuthLoginEndpoint
import energy.lux.engine.EnergyModel
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import energy.lux.service.testSession
import energy.lux.uplux.JWTDecoder
import energy.lux.uplux.UserScenarioRepository
import io.minio.MinioClient
import java.time.Instant
import java.util.Date
import java.util.UUID
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NO_CONTENT
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The LUX Orchestrator logs the user who started the model in, so the model saves their scenarios.
 *
 * The tokens are signed with a key of the test instead of Keycloak's.
 */
class AuthLoginEndpointTest {

    private val keycloakKey: OctetKeyPair = OctetKeyPairGenerator(Curve.Ed25519).generate()
    private val repositoryUsers = mutableListOf<UUID>()
    private val session: SimulationSession = testSession(EnergyModel())
    private val sessions = SessionRegistry(
        initialSessions = mapOf("businesspark" to session),
        makeUserScenarioRepository = ::unreachableRepository,
    )
    private val endpoint = AuthLoginEndpoint(sessions, JWTDecoder(Ed25519Verifier(keycloakKey.toPublicJWK())))

    @Test
    fun anAccessTokenLogsTheUserIn() {
        val user = UUID.randomUUID()

        val response = logIn("""{"accessToken":"${token(user)}"}""")

        assertEquals(NO_CONTENT, response.status)
        assertEquals(listOf(user), repositoryUsers)
        assertTrue(session.catalog.scenarios().hasUserScenarioRepository(), "the open model can't save scenarios")
    }

    @Test
    fun aTokenNotSignedByKeycloakIsRefused() {
        val otherKey = OctetKeyPairGenerator(Curve.Ed25519).generate()

        val response = logIn("""{"accessToken":"${token(UUID.randomUUID(), key = otherKey)}"}""")

        assertEquals(UNAUTHORIZED, response.status)
        assertNotLoggedIn()
    }

    @Test
    fun anExpiredTokenIsRefused() {
        val response = logIn("""{"accessToken":"${token(UUID.randomUUID(), expiresAt = Instant.now().minusSeconds(60))}"}""")

        assertEquals(UNAUTHORIZED, response.status)
        assertNotLoggedIn()
    }

    @Test
    fun theSameUserMayLogInAgain() {
        val user = UUID.randomUUID()
        logIn("""{"accessToken":"${token(user)}"}""")

        val response = logIn("""{"accessToken":"${token(user)}"}""")

        assertEquals(NO_CONTENT, response.status)
    }

    @Test
    fun aLoginWithoutTokensIsABadRequest() {
        assertEquals(BAD_REQUEST, logIn("""{}""").status)
        assertEquals(BAD_REQUEST, logIn("""{"accessToken":""}""").status)
        assertEquals(BAD_REQUEST, logIn("""{"idToken":"${token(UUID.randomUUID())}"}""").status)
        assertEquals(BAD_REQUEST, logIn("not json").status)
        assertNotLoggedIn()
    }

    @Test
    fun theServerAnswersTheLogin() {
        // Keycloak's key, not the test's, so this token is refused, but only by the login endpoint.
        val response = createHandler(sessions)(
            Request(PUT, "/auth/login").body("""{"accessToken":"${token(UUID.randomUUID())}"}"""),
        )

        assertEquals(UNAUTHORIZED, response.status)
    }

    private fun logIn(body: String): Response =
        endpoint.handle(Request(PUT, "/auth/login").body(body))

    private fun assertNotLoggedIn() {
        assertEquals(emptyList<UUID>(), repositoryUsers)
        assertFalse(session.catalog.scenarios().hasUserScenarioRepository(), "the model saves scenarios without a user")
    }

    private fun token(
        user: UUID,
        key: OctetKeyPair = keycloakKey,
        expiresAt: Instant = Instant.now().plusSeconds(300),
    ): String {
        val claims = JWTClaimsSet.Builder()
            .subject(user.toString())
            .expirationTime(Date.from(expiresAt))
            .build()
        return SignedJWT(JWSHeader(JWSAlgorithm.EdDSA), claims)
            .apply { sign(Ed25519Signer(key)) }
            .serialize()
    }

    /** Lists no saved scenarios: nothing answers at its address. */
    private fun unreachableRepository(user: UUID, dataset: String): UserScenarioRepository =
        UserScenarioRepository.lombokBuilder().also { repositoryUsers += user }
            .minioClient(MinioClient.builder().endpoint("http://127.0.0.1:1").credentials("test", "test").build())
            .scenarioBucket("user-scenarios")
            .modelName(dataset)
            .userId(user)
            .build()
}
