package energy.lux.service

/**
 * A rejected capacity-sharing contract: the sender has less capacity than the requested contract needs.
 *
 * The source pops up its error screen here (`f_setErrorScreen` + `return false`). Headless there is no
 * screen, so the source's own message travels with this exception instead, together with which refusal it
 * is and the values it names, so the screen can write it in the chosen language.
 * [energy.lux.endpoints.CapacitySharingPostEndpoint] answers it with `422 {"kind":"capacity", ...}`.
 *
 * Two related failures are answered differently: [IllegalStateException] for missing connections or a
 * connection picked twice (the source itself throws, answered 400) and [IllegalArgumentException] for
 * bad input (answered 400).
 */
class CapacityCheckFailedException @JvmOverloads constructor(
    message: String,
    /** Which refusal this is, from [energy.lux.dto.CapacitySharingRefusalReason]. */
    val reason: String? = null,
    /** The owner of the connection that would give the capacity. */
    val sender: String? = null,
    /** The most capacity the contract would ask of the sender in any hour. */
    val requested_kW: Double? = null,
) : RuntimeException(message)
