package com.anylogic.engine;

/**
 * anylogic-compat: opaque base type for the ported engine agents. In AnyLogic this is a heavy runtime
 * class; the headless calc only needs it as a base with an onCreate hook, the two obfuscated fields
 * (`d` owner, `j` population) that forceSetOwner() pokes via reflection, and a handful of inherited
 * helpers the agent code calls unqualified (RNG, GIS, engine lifecycle).
 */
public class Agent {
    Agent d;           // owner (set reflectively by forceSetOwner)
    AgentArrayList j;  // owning population (set reflectively by forceSetOwner)

    /**
     * Seeded RNG behind uniform_discr. TODO(parity, MIGRATION_PLAN_FABLE §6): the loader's discrete draws
     * (charger-profile / DHW / pattern-row assignment) must be replayed from a pinned-randomness manifest
     * for golden-master parity; the fixed seed here only makes runs self-consistent, not AnyLogic-equal.
     */
    private static final java.util.Random RNG = new java.util.Random(20240101L);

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
