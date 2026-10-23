package energy.lux.service

import energy.lux.engine.energyassets.J_EA

/** How much memory a [BallastAsset] holds: far more than the rest of a model made by hand. */
const val BALLAST_BYTES = 200 * 1024 * 1024

/**
 * An asset that holds a large block of memory, so whether its model is still in memory shows in the memory in use.
 * The block is never saved along with the model.
 */
class BallastAsset : J_EA() {
    @Suppress("unused")
    @Transient
    private val ballast = ByteArray(BALLAST_BYTES)
}

/** The memory in use after a full collection, in bytes. */
fun heapInUseAfterCollection(): Long {
    repeat(3) {
        System.gc()
        Thread.sleep(100)
    }
    val runtime = Runtime.getRuntime()
    return runtime.totalMemory() - runtime.freeMemory()
}
