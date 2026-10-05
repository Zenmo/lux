package energy.lux.loader.temporary;

/**
 * PHASE 2 Stage B: the injectable loader RNG (FABLE §6). The AnyLogic loader draws random numbers via the
 * {@code Agent} instance methods {@code uniform_discr}/{@code randomTrue}/{@code uniform}/{@code random}, all
 * fed by the model's single default RNG. The headless loader is not an {@code Agent}, so those draws are
 * routed through this interface instead, which lets us swap a self-consistent seeded stream (today) for a
 * manifest-replay stream (once the golden-master RNG manifest is captured, G0.3) WITHOUT touching the creators.
 *
 * <p><b>Semantics pinned to AnyLogic</b> (so a future manifest replay is bit-faithful):
 * <ul>
 *   <li>{@code uniformDiscr(min,max)} returns a uniform int in {@code [min, max]} — INCLUSIVE of both ends
 *       (matches {@code com.anylogic.engine.Agent.uniform_discr} = {@code min + nextInt(max-min+1)}).</li>
 *   <li>{@code randomTrue(p)} = {@code random() < p}.</li>
 *   <li>{@code uniform(min,max)} = {@code min + random()*(max-min)}.</li>
 *   <li>{@code random()} = uniform in {@code [0,1)}.</li>
 * </ul>
 *
 * <p><b>Parity note.</b> The seeded default is <em>self-consistent</em> (a fixed seed → reproducible runs)
 * but NOT AnyLogic-equal — the AnyLogic default RNG stream is different. For golden-master parity the captured
 * draw manifest must be replayed here. For BUSINESSPARK "Huidige situatie" the ONLY loader RNG consumer is the
 * CS1 charging-station session build (charger-profile pool picks + per-session V2G Bernoulli); companies are
 * NOT fully deterministic (survey petroleum cars draw uniform(0.7,1.3)/car for gasoline scaling + engine-side
 * trip-tracker uniform_discr/vehicle) and houses are absent. That petroleum RNG divergence is mean-preserving
 * (BUSINESSPARK +89.15 MWh = +0.46% of 19531, sign-varying per GC, ~1/sqrt(N)) - verbatim-faithful, bit-parity
 * needs the G0.3 manifest. Prior "companies fully deterministic" claim was stale.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public interface LoaderRandom {

    /** Uniform integer in [min, max], inclusive of both ends (AnyLogic {@code uniform_discr}). */
    int uniformDiscr(int min, int max);

    /** Bernoulli: true with probability p (AnyLogic {@code randomTrue}); = {@code random() < p}. */
    boolean randomTrue(double p);

    /** Uniform double in [min, max) (AnyLogic {@code uniform(min,max)}). */
    double uniform(double min, double max);

    /** Uniform double in [0, 1) (AnyLogic {@code random}). */
    double random();

    default <T> T getRandom(java.util.List<T> list) {
        return list.get(uniformDiscr(0, list.size() - 1));
    }

    default <T> T removeRandom(java.util.List<T> list) {
        return list.remove(uniformDiscr(0, list.size() - 1));
    }

    /** The default seed used by {@link Seeded}, kept equal to the compat shim's engine RNG seed. */
    long DEFAULT_SEED = 20240101L;

    /**
     * Self-consistent seeded implementation. Reproducible across runs with the same seed; NOT AnyLogic-equal.
     * Uses a single {@link java.util.Random} so the draw ORDER is the stream (as in AnyLogic's default RNG).
     */
    final class Seeded implements LoaderRandom {
        private final java.util.Random rng;

        public Seeded() { this(DEFAULT_SEED); }
        public Seeded(long seed) { this.rng = new java.util.Random(seed); }

        @Override public int uniformDiscr(int min, int max) {
            if (max < min) {
                throw new IllegalArgumentException("uniformDiscr: max < min (" + max + " < " + min + ")");
            }
            return min + rng.nextInt(max - min + 1);
        }
        @Override public boolean randomTrue(double p) { return rng.nextDouble() < p; }
        @Override public double uniform(double min, double max) { return min + rng.nextDouble() * (max - min); }
        @Override public double random() { return rng.nextDouble(); }
    }
}
