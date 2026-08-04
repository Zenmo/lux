/**
 * The control layer between a generic web frontend and the AnyLogic-derived engine: what a
 * user can move, and what moving it does. Ten classes, and they come in pairs by design.
 *
 * <p><b>The catalog / effects split.</b> A {@code *Catalog} class carries only the metadata a
 * frontend needs in order to render a control - id, kind, min/max/step, unit, label - plus a
 * reader that reports the control's CURRENT value from live model state. A {@code *Effects}
 * class carries the engine mutation, ported from the AnyLogic ActionCode of the corresponding
 * control. The frontend never sees an effect, and an effect never formats a string. That is
 * why adding a control is a catalog edit plus an effect edit and never a change to a screen:
 * no screen in this project hard-codes a control list.
 *
 * <p><b>One convention holds across every effect here and is easy to miss when reading a
 * single file: the UI tail is stripped.</b> Practically every AnyLogic slider or checkbox
 * ActionCode ends with {@code zero_Interface.f_setScenarioToCustom()} followed by
 * {@code f_resetSettings()} - the per-control recompute. Those two lines are deliberately not
 * ported. The server applies a whole POST batch and then runs
 * {@code em.f_runRapidSimulation()} exactly once, which is the headless equivalent of the
 * source's {@code b_runningMainInterfaceScenarios} batch guard. An effect that recomputed on
 * its own would be both slower and, because the batch would then run against partially
 * applied state, a different answer.
 *
 * <p><b>Physics is faithful, bug-for-bug.</b> The mutations are verbatim ports including
 * their quirks - rounding, ignored planned values, idempotent early returns. Where something
 * is RECONSTRUCTED, STRIPPED or NOT PORTED, the class javadoc says so in those words. That
 * vocabulary is a convention rather than prose, and it is what makes the deviations greppable.
 *
 * <p><b>Provisional (Track K standing constraint).</b> This whole layer is additive and
 * swappable: it moves to the middle layer when Erik's API design (issue #2) lands. Nothing
 * else in the backend depends on its shape - {@code energy.lux.uiservices.server} calls into it, and it
 * calls out only into the model.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.uiservices.catalog;
