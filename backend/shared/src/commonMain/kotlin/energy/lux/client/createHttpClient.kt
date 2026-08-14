package energy.lux.client

import io.ktor.client.HttpClient

internal expect fun createHttpClient(): HttpClient
