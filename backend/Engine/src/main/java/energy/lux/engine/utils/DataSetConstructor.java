package energy.lux.engine.utils;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;

/**
 * DataSetConstructor
 */
public class DataSetConstructor {
    private static final int HOURS_IN_WEEK = 168;

    /*
   * Returns a new "empty" DataSet.
   * It is empty in the sense that it has value zero for all timesteps that are before the current model time.
   */
    public static DataSet getNewLiveWeekDataSet(TimeParameters timeParameters, TimeVariables timeVariables) {
        DataSet dataSet = new DataSet(roundToInt(HOURS_IN_WEEK / timeParameters.getTimeStep_h()));

        double endTime = timeVariables.getSimulationTime_h();
        double startTime = max(0, timeVariables.getSimulationTime_h() - HOURS_IN_WEEK);

        for (double t = startTime; t <= endTime; t += timeParameters.getTimeStep_h()) {
            dataSet.add(t, 0);
        }

        return dataSet;
    }
}
