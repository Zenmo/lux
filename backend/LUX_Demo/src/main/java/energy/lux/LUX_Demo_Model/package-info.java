/**
 * Command-line entry points. Every class in this package is a {@code main()} and nothing
 * else: resolve a dataset path, load it headless, optionally apply a scenario, run one
 * simulated year, emit the result. <b>No physics lives here.</b> The engine is
 * {@code energy.lux.engine}, the mutations are {@code energy.lux.uiservices.catalog}; these four classes
 * only sequence them, so a change here can move a number by changing WHICH calls are made,
 * never by changing what they do.
 *
 * <p><b>Each class has a matching Gradle task</b> (in {@code backend/LUX_Demo/build.gradle.kts}),
 * which is the supported way to run it: the {@code JavaExec} task supplies the runtime
 * classpath that a bare {@code java} invocation has to reconstruct by hand.
 *
 * <ul>
 *   <li>{@code ./gradlew :LUX_Demo:runBusinessparkElectricity} runs
 *       {@link energy.lux.LUX_Demo_Model.RunBusinessparkElectricity}, which writes KPIs and the results
 *       JSON to a path given as its second argument.</li>
 *   <li>{@code ./gradlew :LUX_Demo:runResidentialElectricity} runs
 *       {@link energy.lux.LUX_Demo_Model.RunResidentialElectricity}, the same for the Woonwijk dataset.</li>
 *   <li>{@code ./gradlew :LUX_Demo:runWoonwijkScenarios} runs
 *       {@link energy.lux.LUX_Demo_Model.RunWoonwijkScenarios}, which prints one KPI line per scenario
 *       and writes no file.</li>
 *   <li>{@code ./gradlew :LUX_Demo:runCatalogServer} runs
 *       {@link energy.lux.LUX_Demo_Model.RunCatalogServer}, which hands the loaded model to
 *       {@code energy.lux.uiservices.server.CatalogServer} and then blocks. It is the only one of the
 *       four that does not terminate on its own.</li>
 * </ul>
 *
 * <p><b>The four bit-exact anchors are not measured from this package.</b> They are JUnit
 * tests in {@code energy.lux.parity}, run by {@code ./gradlew :parity:test}. These entry
 * points are for inspection and for driving the frontend, not for gating a merge.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.LUX_Demo_Model;
