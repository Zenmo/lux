/**
 * The HTTP surface, and the whole of it: one class,
 * {@link energy.lux.uiservices.server.CatalogServer}, on the JDK's own
 * {@code com.sun.net.httpserver.HttpServer}. There is no web framework, no router table and
 * no controller hierarchy - deliberately, because this layer is provisional (Track K: it
 * moves to the middle layer when Erik's API design, issue #2, lands) and an abstraction built
 * now would be an abstraction thrown away then.
 *
 * <p><b>The invariant that makes this package safe to change: it does not touch physics.</b>
 * Measured on this tree, the only engine method the package calls directly is
 * {@code em.f_runRapidSimulation()}. Every mutating request routes through
 * {@code energy.lux.uiservices.catalog} or {@code energy.lux.uiservices.scenario} instead: a handler parses the
 * request, takes the per-dataset lock, calls a catalog effect, runs ONE recompute, and
 * serialises the result through {@code energy.lux.uiservices.results}. A handler that reached into
 * {@code energy.lux.engine} and set something itself would be the one change here capable of
 * moving an anchor - and nothing in the build would stop it, because the rule is a convention
 * rather than a compile error. It therefore has to be read.
 *
 * <p><b>One recompute per request, not one per value.</b> A {@code POST /values} carrying
 * twenty slider changes applies all twenty and then simulates the year once. That is the
 * headless equivalent of the AnyLogic {@code b_runningMainInterfaceScenarios} batch guard,
 * and it is also why the effect classes strip their per-control recompute tails - see the
 * package documentation of {@code energy.lux.uiservices.catalog}.
 *
 * <p><b>Concurrency and trust.</b> Datasets load lazily on first request and are cached;
 * access is serialised per dataset, so a recompute can never race a read. CORS is wide open
 * and there is no authentication of any kind: this is a localhost development tool, and
 * exposing it on a routable address would expose the model, not merely the API.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.uiservices.server;
