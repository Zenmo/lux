package com.anylogic.engine;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * anylogic-compat: opaque base type for the ported engine agents. In AnyLogic this is a heavy runtime
 * class; the headless calc only needs it as a base with an onCreate hook, the two obfuscated fields
 * (`d` owner, `j` population) that forceSetOwner() pokes via reflection, and a handful of inherited
 * helpers the agent code calls unqualified (RNG, GIS, engine lifecycle).
 */
@JsonIgnoreProperties({"d", "j", "__gisLat", "__gisLon", "__gisPosSet"})
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class Agent {
    Agent d;           // owner (set reflectively by forceSetOwner)
    AgentArrayList j;  // owning population (set reflectively by forceSetOwner)

    /**
     * Seeded RNG behind uniform_discr. TODO(parity, MIGRATION_PLAN_FABLE §6): the loader's discrete draws
     * (charger-profile / DHW / pattern-row assignment) must be replayed from a pinned-randomness manifest
     * for golden-master parity; the fixed seed here only makes runs self-consistent, not AnyLogic-equal.
     */
    private static final long RNG_SEED = 20240101L;
    private static final java.util.Random RNG = new java.util.Random(RNG_SEED);

    /**
     * <b>THE ROLLBACK SWITCH (2026-07-25, Auke's call).</b> {@code true} = every model load restarts this
     * stream at {@link #RNG_SEED}; {@code false} = the pre-2026-07-25 behaviour, one stream that runs on
     * across loads for the life of the process.
     *
     * <p><b>Why it was flipped on.</b> This is ONE process-wide stream and it was never reset, so the numbers
     * a model got depended on what had been built before it in the same JVM. Measured 2026-07-25, BUSINESSPARK
     * {@code consumed_MWh}, same code / data / machine: <b>47786.55129723124</b> as the first model in a fresh
     * JVM, <b>47665.876366483215</b> after one earlier BUSINESSPARK build, <b>47954.4487810076</b> after one
     * earlier WOONWIJK build — a 0.35 % spread from execution order alone (WOONWIJK energy assets moved 4429 →
     * 4430 the same way). Harmless for a one-shot CLI, not harmless for {@code CatalogServer}, which stays up
     * and loads dataset after dataset: the same customer asking for the same scenario could get a different
     * answer depending on the server's uptime, with no bug to point at. Reproducibility, not accuracy, is what
     * the reset buys — 0.35 % is small next to the model's own uncertainty.
     *
     * <p><b>To roll back, either</b> (a) flip this one word to {@code false} — {@link #resetRandomStream()}
     * then becomes a no-op and nothing else in the codebase changes, or (b) comment out the single
     * {@code Agent.resetRandomStream()} call at the top of {@code Loader.loadAndBuild()}, where the
     * pre-2026-07-25 line is preserved as a comment. Either restores the old behaviour exactly.
     *
     * <p><b>What it does NOT fix</b> (deliberately out of scope, still on the Monday dossier — the full call-site
     * census is in {@code lux-vault\Plans\Dossier - post-load RNG stream sharing.md}). <b>Corrected 25 Jul,
     * after that census:</b> this note first said post-load slider effects that add hobs or vehicles keep
     * consuming the stream. Measured, that is not what the code does — no hob is ever constructed
     * ({@code new J_EAConversionHob} occurs nowhere in {@code backend\Engine\src\main\java}), and the only
     * post-load vehicle creators sit in the Bedrijventerrein scenario path, which does a fresh load — and
     * therefore a reset — immediately before applying. What IS path-dependent after a load is the catalog
     * layer's own three seeded slider streams, which are separate objects, not this one, and whose
     * non-reversibility is documented as faithful to AnyLogic. The one live exposure left here is <b>thread
     * sharing</b>: this is a single static stream, and {@code CatalogServer} serializes per DATASET, so two
     * datasets served at once would interleave their draws. Read from the code, never measured. And none of
     * this is AnyLogic parity: the seed makes us self-consistent, not AnyLogic-equal — that still needs the
     * pinned-randomness manifest (FABLE §6).
     */
    public static final boolean RESET_RNG_PER_MODEL_LOAD = true;

    /**
     * Restart the process-wide engine stream at its pinned seed, so this model load draws the same numbers a
     * first-in-a-fresh-JVM load would. Called once at the top of {@code Loader.loadAndBuild()}.
     * {@code Random.setSeed(s)} puts the generator in exactly the state {@code new Random(s)} would.
     * No-op when {@link #RESET_RNG_PER_MODEL_LOAD} is {@code false}.
     */
    public static void resetRandomStream() {
        if (!RESET_RNG_PER_MODEL_LOAD) return; // rollback path: leave the stream where the previous load left it
        RNG.setSeed(RNG_SEED);
    }

    public Agent() {}
    public void onCreate() {}

    public Agent getParentAgent() { return d; }
    public Engine getEngine() { return new Engine(); }

    /** AnyLogic uniform_discr(min,max): uniform integer in [min, max] inclusive. */
    public int uniform_discr(int min, int max) { return min + RNG.nextInt(max - min + 1); }

    /**
     * AnyLogic randomTrue(p): true with probability p, drawn from the same shared default generator.
     * ALWAYS consumes one draw — including {@code randomTrue(1.0)} — which the Zero_Interface fixed-seed
     * shuffle ({@code f_shuffleListWithFixedSeed}) depends on for its draw-count semantics.
     */
    public boolean randomTrue(double probability) { return RNG.nextDouble() < probability; }

    // GIS position stored by setLatLon; read by getNearestAgent (planar Euclidean argmin on raw lat/lon).
    double __gisLat, __gisLon;
    boolean __gisPosSet = false;

    /** GIS: store the agent's position headless (faithful to AnyLogic setLatLon, which fixes the agent's coords). */
    public void setLatLon(double lat, double lon) {
        this.__gisLat = lat;
        this.__gisLon = lon;
        this.__gisPosSet = true;
    }

    /**
     * AnyLogic {@code getNearestAgent}: argmin over the agents by AnyLogic's CONTINUOUS-space squared
     * Euclidean distance on the raw (lat, lon) set via {@link #setLatLon} — NOT a great-circle GIS distance.
     * AnyLogic's built-in getNearestAgent delegates to {@code ExtAgentWithSpatialMetrics} -> continuous
     * {@code distanceToSq} (javap-verified: Euclidean on the agent (x,y)); the Zero model holds the node/
     * company position as raw lat/lon in that continuous space, so latitude and longitude act as flat
     * Cartesian axes with NO cos(latitude) weighting. Confirmed against the BUSINESSPARK golden: this planar
     * metric reproduces AnyLogic's nearest-transformer assignment for 206/208 companies (incl. all 34 that
     * the great-circle version got wrong); great-circle matched only 173/208. Every BUSINESSPARK company is
     * assigned this way (BUILDINGS.GRIDNODE_ID is null for 769/771 rows -> no data node -> nearest-trafo).
     * First minimum in iteration order wins (strict {@code <}), faithful to AnyLogic's tie-handling.
     */
    public <T> T getNearestAgent(Iterable<T> agents) {
        T best = null;
        double bestD = Double.POSITIVE_INFINITY;
        for (T t : agents) {
            Agent a = (Agent) t; // candidates are Agent subtypes (GridNode)
            double dLat = this.__gisLat - a.__gisLat, dLon = this.__gisLon - a.__gisLon;
            double d = dLat * dLat + dLon * dLon; // squared planar Euclidean on raw (lat,lon) == AnyLogic distanceToSq
            if (d < bestD) { bestD = d; best = t; } // STRICT < so the first minimum in iteration order wins
        }
        return best;
    }

    /** GUI concept; no-op headless (balance/heat-unbalance warnings become logged, not paused). */
    public void pauseSimulation() { }

    /** AnyLogic model clock; only appears in trace lines here (the calc uses J_TimeVariables.t_h). */
    public double time(int unit) { return 0.0; }
}
