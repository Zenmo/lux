package energy.lux.uiservices.customgc;

/**
 * Which of the three things the user can draw onto the map this connection is — the lux2 name for AnyLogic's
 * three parallel collections on {@code tabElectricity} ({@code c_customSolarfarmGCs},
 * {@code c_customWindfarmGCs}, {@code c_customGridBatteryGCs}).
 *
 * <p>The source keeps them apart by asking three {@code contains()} questions in a fixed order; one enum says
 * the same thing once and is what the settings page keys off.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public enum CustomGcKind {
    SOLARFARM,
    WINDFARM,
    BATTERY
}
