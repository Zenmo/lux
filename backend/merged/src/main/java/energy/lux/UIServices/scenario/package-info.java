/**
 * The company screen's engine side: three classes that are all ports of <b>one</b> AnyLogic
 * source file, {@code UI_company/Code/Functions.java} (plus, for the trip configurator,
 * {@code Classes/Class.J_CustomTripTrackerGenerator.java}). Reading any one of them on its own
 * hides that, and hides why they share so many conventions.
 *
 * <ul>
 *   <li>{@link energy.lux.UIServices.scenario.CompanyScenario} - the non-vehicle per-company effects
 *       (capacity, battery, PV, heating type) and the two Current/Future assemble-and-apply
 *       entry points.</li>
 *   <li>{@link energy.lux.UIServices.scenario.VehicleScenario} - the EV / petroleum / hydrogen
 *       conversion layer.</li>
 *   <li>{@link energy.lux.UIServices.scenario.TripConfiguration} - the "Rijtijden configureren" 7x24
 *       week grid, and the trip-tracker swap it performs on every vehicle of a class.</li>
 * </ul>
 *
 * <p><b>The shared problem, and the three different answers to it.</b> In AnyLogic all of
 * this lives on a single shared {@code UI_company} agent, whose instance fields hold the state
 * of whichever connection the user last clicked. Headless there is no such agent, so every
 * function here becomes a static method over a passed {@link energy.lux.Engine.EnergyModel EnergyModel}
 * and {@link energy.lux.Engine.GridConnections.GridConnection GridConnection}, and the agent's instance
 * state has to be rehomed.
 * Each class picked the smallest thing that worked, and the difference between them is
 * deliberate: {@code CompanyScenario} needs no state at all (its effects are stateless);
 * {@code VehicleScenario} builds a fresh per-call {@code Counters} object; and
 * {@code TripConfiguration}, whose state must SURVIVE between requests so that reopening the
 * dialog shows what was set, keeps a synchronized {@code WeakHashMap} keyed by the model - so
 * a scenario reload that swaps the model takes its trip configurations with it instead of
 * leaking them onto the next one.
 *
 * <p><b>UI setValue calls are folded, not simulated.</b> The source's action bodies move
 * sliders and checkboxes and then let those controls' own actions fire. Here the effect
 * function is called directly, confirmed per control against
 * {@code UI_company/Levels/Level.level.xml}; the "update the other two sliders" and
 * {@code f_setScenario(2)} tails are UI-only and are no-ops headless.
 *
 * <p><b>RNG is the thing to check before changing anything here.</b> A Current apply draws no
 * random numbers at all, which is what keeps the BUSINESSPARK-Huidige anchor byte-identical;
 * only net-additional vehicles in a Future scenario reach a draw. Each class javadoc states
 * its own measured position - treat those statements as load-bearing, not as commentary.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.UIServices.scenario;
