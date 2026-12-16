package energy.lux.endpoints

import energy.lux.dto.dtoJson
import energy.lux.service.SessionRegistry
import energy.lux.uplux.JWTDecoder
import java.util.UUID
import kotlinx.serialization.Serializable
import org.http4k.core.Method.PUT
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NO_CONTENT
import org.http4k.core.Status.Companion.UNAUTHORIZED
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind

/**
 * The access token of the user to log in.
 */
@Serializable
data class LoginRequest(
    val accessToken: String,
)

/**
 * Log a user in (`PUT /auth/login`), so the model saves their scenarios.
 *
 * The LUX Orchestrator calls this with the access token of the user who started the model, before it lets them in.
 * Its proxy refuses this path, so a user can't log in as someone else.
 * Uplux checks that Keycloak signed the token and that it has not expired.
 */
class AuthLoginEndpoint(
    private val sessions: SessionRegistry,
    private val jwtDecoder: JWTDecoder = JWTDecoder(),
) {
    val route: RoutingHttpHandler = "/auth/login" bind PUT to ::handle

    fun handle(request: Request): Response {
        val login = try {
            dtoJson.decodeFromString(LoginRequest.serializer(), request.bodyString())
        } catch (exception: Exception) {
            return Response(BAD_REQUEST).body("""{"error":"invalid login request"}""")
        }
        if (login.accessToken.isBlank()) {
            return Response(BAD_REQUEST).body("""{"error":"missing accessToken"}""")
        }
        val userId = userIdOf(login.accessToken)
            ?: return Response(UNAUTHORIZED).body("""{"error":"invalid token"}""")
        sessions.logIn(userId)
        return Response(NO_CONTENT)
    }

    private fun userIdOf(token: String): UUID? =
        try {
            jwtDecoder.jwtToUserId(token)
        } catch (exception: Exception) {
            null
        }
}
