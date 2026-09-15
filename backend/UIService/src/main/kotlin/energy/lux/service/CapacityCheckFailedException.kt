package energy.lux.service

/**
 * A rejected capacity-sharing contract: the sender has less capacity than the requested contract needs.
 *
 * The source pops up its error screen here (`f_setErrorScreen` + `return false`). Headless there is no
 * screen, so the source's own message travels with this exception instead.
 * [energy.lux.endpoints.CapacitySharingPostEndpoint] answers it with `422 {"kind":"capacity", ...}`.
 *
 * Two related failures are answered differently: [IllegalStateException] for missing connections or a
 * connection picked twice (the source itself throws, answered 400) and [IllegalArgumentException] for
 * bad input (answered 400).
 */
class CapacityCheckFailedException(message: String) : RuntimeException(message)
