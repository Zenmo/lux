package energy.lux.service

import energy.lux.dto.ResultsResponse
import energy.lux.dto.ValuesAppliedResponse

/** What a `POST /values` write produced. */
sealed interface ValuesResult {
    /** The engine's own slider values after the write; no simulation run was done. */
    data class Applied(val response: ValuesAppliedResponse) : ValuesResult

    /** The simulation results after applying the values. */
    data class Recomputed(val results: ResultsResponse) : ValuesResult
}
