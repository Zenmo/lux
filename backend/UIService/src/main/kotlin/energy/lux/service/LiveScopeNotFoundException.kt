package energy.lux.service

/**
 * A live-data scope the session does not stream: an unknown connection/coop/node id, or a scope the
 * service does not support yet. Maps to 404; a malformed request is a plain [IllegalArgumentException].
 */
class LiveScopeNotFoundException(message: String) : IllegalArgumentException(message)
