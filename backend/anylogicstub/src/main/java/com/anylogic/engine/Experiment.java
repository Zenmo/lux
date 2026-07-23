package com.anylogic.engine;

/** anylogic-compat: experiment handle. J_TimeVariables.getDate(Experiment) is dead code but must compile. */
public class Experiment {
    private final Engine engine = new Engine();
    public Engine getEngine() { return engine; }
}
