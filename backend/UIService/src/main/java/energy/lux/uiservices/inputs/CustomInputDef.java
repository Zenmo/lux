package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

/// The definition of a button that adds a solar park, wind park or battery the user draws on the map. Like an InputDef,
/// but its effect gets the place the user picked on the map instead of a value.
public record CustomInputDef(
    String id,
    String labelDutch,
    String labelEnglish,
    Effect effect,
    String infoDutch,
    String infoEnglish
) {
    public CustomInputDef(String id, String labelDutch, String labelEnglish, Effect effect) {
        this(id, labelDutch, labelEnglish, effect, null, null);
    }

    public CustomInputDef withInfo(String infoDutch, String infoEnglish) {
        return new CustomInputDef(id, labelDutch, labelEnglish, effect, infoDutch, infoEnglish);
    }

    /// Makes the drawn asset at the picked place, on the picked transformer. The place is the drawn corners, or the
    /// clicked point, as latitude and longitude pairs.
    @FunctionalInterface
    public interface Effect {
        GridConnection apply(EnergyModel em, double[] place, String gridNodeId);
    }
}
