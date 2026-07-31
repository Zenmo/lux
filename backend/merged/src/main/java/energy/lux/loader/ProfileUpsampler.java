package energy.lux.Loader;

import energy.lux.Engine.J_ProfilePointer;
import energy.lux.Engine.OptionLists.OL_ProfileUnits;

/**
 * PHASE 2: faithful reimplementation of the AnyLogic loader's profile upsampling.
 *
 * <p>The engine runs quarter-hourly (0.25 h, 35040 steps/yr) but the default reference profiles arrive
 * HOURLY (8760 rows). {@code Zero_Loader.f_createProfilePointer} (Functions.java:5249-5276) upsamples them
 * ONCE at load time by sampling an AnyLogic {@code TableFunction(args, vals, INTERPOLATION_LINEAR, 2,
 * OUTOFRANGE_REPEAT, 0.0)} on the aligned 0.25 h grid, then stores the resulting primitive {@code double[]}
 * in a {@link J_ProfilePointer} that samples it at run time by pure zero-order-hold. No TableFunction is
 * retained at runtime.
 *
 * <p>{@link #tfGetLinearRepeat} reproduces {@code com.anylogic.engine.TableFunction.get(t)} for
 * INTERPOLATION_LINEAR + OUTOFRANGE_REPEAT exactly as decompiled from anylogic-datautil.jar
 * (recon: profiles-interp). The subtle part is OUTOFRANGE_REPEAT: for t beyond the last node it WRAPS the
 * phase back into [l[0], l[n-1]) — it does NOT clamp/extrapolate — so the final 3 quarter-hour samples of a
 * 35040 array (t = start+8759.25/.50/.75, beyond node 8759.0) interpolate between hour 0 and hour 1 of the
 * YEAR (a year-boundary wrap), not off the tail. A naïve clamp would diverge here.
 *
 * <p>The int arg {@code 2} is the approximation ORDER and is inert for LINEAR (only used for
 * INTERPOLATION_APPROXIMATION); the trailing {@code 0.0} is the OUTOFRANGE_CUSTOM default and unused under
 * REPEAT — both are ignored here, matching the bytecode.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
final class ProfileUpsampler {
    private ProfileUpsampler() {}

    /**
     * Mirrors {@code f_createProfilePointer} (Functions.java:5249-5276): derive the source spacing from the
     * argument grid, upsample to {@code simTimeStep_h} via linear interpolation when the sim step is finer,
     * and wrap the result in a {@link J_ProfilePointer}.
     *
     * @param offset_h subtracted from arguments[0] to form dataStartTime_h; {@code null} for default profiles.
     */
    static J_ProfilePointer createProfilePointer(String profileID, double[] arguments, double[] values,
                                                 OL_ProfileUnits units, Double offset_h, double simTimeStep_h) {
        // dataTimeStep_h = (args[last]-args[0])/(args.length-1)   (Functions.java:5251)
        double dataTimeStep_h = (arguments[arguments.length - 1] - arguments[0]) / (arguments.length - 1);
        double dataStartTime_h = (offset_h != null) ? arguments[0] - offset_h : arguments[0]; // :5255
        double[] a_profile;
        if (simTimeStep_h < dataTimeStep_h) {                                     // :5257 upsample
            if ((dataTimeStep_h / simTimeStep_h) % 1.0 != 0.0) {                  // :5259 must be integer multiple
                throw new RuntimeException("dataTimeStep_h is not an integer multiple of the model timestep");
            }
            int factor = (int) (dataTimeStep_h / simTimeStep_h);                  // 1.0/0.25 = 4
            a_profile = new double[values.length * factor];                       // 8760*4 = 35040  (:5263)
            for (int i = 0; i < a_profile.length; i++) {                          // :5264-5266
                a_profile[i] = tfGetLinearRepeat(arguments, values, arguments[0] + i * simTimeStep_h);
            }
            dataTimeStep_h = simTimeStep_h;                                        // :5267
        } else if (simTimeStep_h > dataTimeStep_h) {                              // :5268 downsampling unsupported
            throw new RuntimeException("Model timestep is larger than the profile data timestep (downsampling unsupported)");
        } else {                                                                  // :5271 equal -> store as-is
            a_profile = values;
        }
        return new J_ProfilePointer(profileID, a_profile, dataTimeStep_h, dataStartTime_h, units); // :5274
    }

    /**
     * {@code com.anylogic.engine.TableFunction.get(t)} for INTERPOLATION_LINEAR + OUTOFRANGE_REPEAT.
     * l = arguments (ascending), g = values.
     */
    static double tfGetLinearRepeat(double[] l, double[] g, double t) {
        int n = l.length;
        // Range check (get bytecode 216-243): only remap when t is strictly outside [l[0], l[n-1]].
        if (t < l[0] || l[n - 1] < t) {
            // OUTOFRANGE_REPEAT (351-448): truncation-toward-zero phase wrap, then a clamp-to-start guard.
            double range = l[n - 1] - l[0];
            double d = t - l[0];
            int k = (int) (d / range);                       // d2i truncation
            t = (k > 0) ? (t - k * range) : (t + (-k + 1) * range);
            if (t < l[0] || t >= l[n - 1]) t = l[0];         // 414-448
        }
        // LINEAR interpolation (505-595).
        int i = indexOf(l, t);
        if (i == n - 1) {                                    // top node (action != EXTRAPOLATE) -> g[n-1]
            return g[n - 1];
        }
        return g[i] + (g[i + 1] - g[i]) * (t - l[i]) / (l[i + 1] - l[i]);
    }

    /** indexOf(t): index of greatest arg &lt;= t (binarySearch then -i-2), clamped &gt;= 0. */
    static int indexOf(double[] l, double t) {
        int j = java.util.Arrays.binarySearch(l, t);
        if (j < 0) {
            j = -j - 2;
            if (j < 0) j = 0;
        }
        return j;
    }
}
