package energy.lux.engine;

import static com.anylogic.engine.Utilities.traceln;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

import energy.lux.engine.optionlists.OL_ProfileUnits;

/**
 * J_ProfilePointer
 */
// also stores full profiles to file. Maybe arrange a way to 'skip' this?
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_ProfilePointer {
    private String name = "";
    private double currentValue = 0;
    private OL_ProfileUnits profileUnits;
    // Using internal array instead of tableFunction
    private double[] a_profile;
    private double dataTimeStep_h;
    // relative to 00:00h on jan 1st of simulation year
    private double dataStartTime_h;
    private boolean enableProfileLooping = true;
    /** Fraction of a data step by which a time may miss a step boundary and still count as on it. */
    private static final double INDEX_MARGIN_FR = 1e-6;

    /**
     * Default constructor
     */
    public J_ProfilePointer() {
    }

    public J_ProfilePointer(
            String name,
            double[] profile,
            double dataTimeStep_h,
            double dataStartTime_h,
            OL_ProfileUnits profileUnits
    ) {
        if (profileUnits == null) {
            throw new RuntimeException("Attempting to create J_ProfilePointer with null profileUnits!");
        }
        this.name = name;
        this.a_profile = profile;
        this.dataTimeStep_h = dataTimeStep_h;
        this.dataStartTime_h = dataStartTime_h;
        this.profileUnits = profileUnits;
    }

    public void updateValue(double t_h) {
        this.currentValue = this.getValue(t_h);
    }

    public double getCurrentValue() {
        return this.currentValue;
    }

    public double getValue(double time_h) {
        int index_n = indexAt(time_h);
        if (enableProfileLooping && index_n >= a_profile.length) {
            index_n = index_n % a_profile.length;
        } else if (index_n >= a_profile.length) {
            traceln("Time out of upper bound for evaluating J_EAProfile power in profile %s!", this.name);
            throw new RuntimeException(String.format(
                    "Time out of upper bound for evaluating J_EAProfile power! Time is: %s",
                    time_h
            ));
        }
        if (index_n < 0) {
            traceln("Time out of lower bound for evaluating J_EAProfile power in profile %s!", this.name);
            throw new RuntimeException(String.format(
                    "Time out of lower bound for evaluating J_EAProfile power! Time is: %s",
                    time_h
            ));
        }
        double currentValue_kW = this.a_profile[index_n];
        return currentValue_kW;
    }

    /**
     * Which entry of the profile holds {@code time_h}.
     *
     * <p>The margin is for data steps that no double holds exactly, such as one minute (1/60 h). Dividing a time
     * by such a step can land a hair beside the whole number it stands for, and cutting off the decimals then
     * picks the entry before the right one. A position within the margin of a whole number counts as that
     * number. Every other position is cut off as it always was, so for steps that are exact in binary, like
     * 0.25 h and 1 h, nothing changes.
     */
    private int indexAt(double time_h) {
        double position = (time_h - dataStartTime_h) / dataTimeStep_h;
        double nearestWhole = Math.rint(position);
        if (Math.abs(position - nearestWhole) < INDEX_MARGIN_FR) {
            return (int) nearestWhole;
        }
        return (int) position;
    }

    public double[] getAllValues() {
        return this.a_profile.clone();
    }

    public double getDataTimeStep_h() {
        return dataTimeStep_h;
    }

    public double getDataStartTime_h() {
        return dataStartTime_h;
    }

    public double[] getAllShiftedValues() {
        double[] shiftedValues = new double[a_profile.length];
        for (int i = 0; i < a_profile.length; i++) {
            int index_n = indexAt(i * dataTimeStep_h);
            index_n = index_n % a_profile.length;
            if (index_n < 0) {
                index_n += a_profile.length;
            }
            shiftedValues[i] = a_profile[index_n];
        }
        return shiftedValues;
    }

    public OL_ProfileUnits getProfileUnits() {
        return profileUnits;
    }

    public String getName() {
        return this.name;
    }

    @Override
    public String toString() {
        return "profile: " + this.name + " current value: " + this.currentValue;
    }
}
