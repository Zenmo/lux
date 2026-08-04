/**
 * Turns a finished run into JSON. One class,
 * {@link energy.lux.uiservices.results.RapidRunSerializer} - and the package-level fact worth knowing
 * before touching it is a property of what this code does NOT do.
 *
 * <p><b>Nothing in this project is reflectively serialised, and that is load-bearing
 * elsewhere.</b> The results object and its accumulator containers are
 * {@code @JsonIgnoreType}, so Jackson emits nothing for them by default; this serializer
 * instead walks the public getters and the accumulator arrays and builds an explicit, ordered
 * {@code LinkedHashMap} tree per scope. Jackson's {@code ObjectMapper} appears only at the
 * very end, and only ever receives something this code assembled. Measured on this tree:
 * every {@code writeValueAsString} call in {@code energy.lux.uiservices.results},
 * {@code energy.lux.uiservices.server} and {@code energy.lux.parity} takes an explicitly built
 * {@code Map}, {@code ObjectNode} or {@code String}, and not one of them takes a model object.
 *
 * <p>That measurement is the licence for reordering methods in the AnyLogic-derived model
 * classes. Field order still cannot move (initializers run in textual order), but METHOD
 * order can, precisely because no JSON property order is derived from it.
 * <b>Introducing reflective serialisation of a model type here would silently revoke that
 * licence</b> - and no test would go red, because by then the formatter has already run. If
 * this package ever needs {@code mapper.valueToTree(someModelObject)}, that is a decision to
 * take deliberately and write down, not a convenience to reach for.
 *
 * <p>Second property, same spirit: values are emitted RAW from {@code getTimeSeries_kW()},
 * unrounded. The 3-decimal {@code getDataSet()} path exists and is deliberately not used
 * here, because the parity comparison is bit-exact and rounding would make a real divergence
 * invisible.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.uiservices.results;
