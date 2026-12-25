package energy.lux.engine.activitytrackers;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EAConversionHob;
import java.util.*;

/**
 * ActivityTrackerCooking
 */
public class ActivityTrackerCooking extends ActivityTracker {
    private ArrayList<Double> powerFractions_fr = new ArrayList<>();
    private EAConversionHob hob;
    private double powerFraction_fr = 0;
    private boolean cooking = false;
    private TimeParameters timeParameters;
    private Integer csvRowIndex = null;
    private ArrayList<Double> initialStartTimes_h;
    private ArrayList<Double> initialEndTimes_h;
    private ArrayList<Double> storedStartTimes_h;
    private ArrayList<Double> storedEndTimes_h;
    protected ArrayList<Double> startTimes_h = new ArrayList<>();
    protected ArrayList<Double> endTimes_h = new ArrayList<>();

    /**
     * Default constructor
     */
    public ActivityTrackerCooking() {
    }

    public ActivityTrackerCooking(
            TextFile cookingActivitiesCSV,
            int csvRowIndex,
            EAConversionHob hob,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        this.csvRowIndex = csvRowIndex;
        this.hob = hob;
        double time_h = timeVariables.getSimulationTime_h();
        this.timeParameters = timeParameters;

        cookingActivitiesCSV.close();
        cookingActivitiesCSV.canReadMore();
        // Skips first line
        cookingActivitiesCSV.readLine();

        while (roundToInt(cookingActivitiesCSV.readDouble()) != csvRowIndex && cookingActivitiesCSV.canReadMore()) {
            // Skip until rowIndex found
            cookingActivitiesCSV.readLine();
        }
        int currentLineNumber = cookingActivitiesCSV.getLineNumber();
        int numberOfActivities = cookingActivitiesCSV.readInt();

        for (int i = 0; i < numberOfActivities; i++) {
            // Convert data (min) to hours
            startTimes_h.add(cookingActivitiesCSV.readDouble() / 60.0);
            // Convert data (min) to hours
            endTimes_h.add(cookingActivitiesCSV.readDouble() / 60.0);
            powerFractions_fr.add(cookingActivitiesCSV.readDouble() / hob.getOutputCapacity_kW());
        }

        while (startTimes_h.get(eventIndex) - time_h < 0) {
            startTimes_h.set(
                    eventIndex,
                            startTimes_h.get(eventIndex)
                    + 24 // Source data is always just one day, repeating every day.

            );
            endTimes_h.set(
                    eventIndex,
                            endTimes_h.get(eventIndex)
                    + 24 // Source data is always just one day, repeating every day.

            );
            eventIndex++;
            if (eventIndex > startTimes_h.size() - 1) {
                eventIndex = 0;
            }
        }

        initialStartTimes_h = new ArrayList<>(startTimes_h);
        initialEndTimes_h = new ArrayList<>(endTimes_h);
    }

    public void manageActivities(TimeVariables timeVariables) {
        double time_h = timeVariables.getSimulationTime_h();

        if (cooking) {
            if (time_h >= endTimes_h.get(eventIndex)) {
                // end cooking session. Also check if a new one starts in this
                // timestep!
                // factor to compensate for the fact that you might not be cooking for the entire timestep.
                double fraction = (time_h - this.endTimes_h.get(this.eventIndex)) / this.timeParameters.getTimeStep_h();
                this.powerFraction_fr = fraction * this.powerFractions_fr.get(this.eventIndex);

                startTimes_h.set(eventIndex, startTimes_h.get(eventIndex) + 24);
                endTimes_h.set(eventIndex, endTimes_h.get(eventIndex) + 24);
                eventIndex++;
                if (eventIndex >= startTimes_h.size()) {
                    eventIndex = 0;
                }
                cooking = false;

                if (time_h >= startTimes_h.get(eventIndex)) {
                    // factor to compensate for the fact that you might not be cooking for the entire
                    // timestep.
                    fraction = (time_h - this.startTimes_h.get(this.eventIndex)) / this.timeParameters.getTimeStep_h();
                    this.powerFraction_fr = fraction * this.powerFractions_fr.get(this.eventIndex);
                    cooking = true;
                    traceln(
                            "Starting next cooking session in same timestep as previous session ended!! Rowindex %s, "
                            + "eventIndex %s\\\", rowIndex, eventIndex"
                    );
                }
            } else {
                this.powerFraction_fr = this.startTimes_h.get(this.eventIndex);
            }
        } else if (time_h >= startTimes_h.get(eventIndex)) {
            // start cooking session. Also check if it ends within this timestep!
            // factor to compensate for the fact that you might not be cooking for the entire timestep.
            double fraction = (time_h - this.startTimes_h.get(this.eventIndex)) / this.timeParameters.getTimeStep_h();
            this.powerFraction_fr = fraction * this.powerFractions_fr.get(this.eventIndex);
            cooking = true;
            if (time_h >= endTimes_h.get(eventIndex)) {
                // end cooking session in the same timestep? Still need to fix energy
                // use for this case!!
                fraction = (this.endTimes_h.get(this.eventIndex) - this.startTimes_h.get(this.eventIndex)) / this.timeParameters.getTimeStep_h();
                this.powerFraction_fr = fraction * this.powerFractions_fr.get(this.eventIndex);

                startTimes_h.set(eventIndex, startTimes_h.get(eventIndex) + 24);
                endTimes_h.set(eventIndex, endTimes_h.get(eventIndex) + 24);
                eventIndex++;
                if (eventIndex >= startTimes_h.size()) {
                    eventIndex = 0;
                }
                cooking = false;
            }
        } else {
            this.powerFraction_fr = 0;
        }
        hob.updateAllFlows(powerFraction_fr, timeVariables);
    }

    @Override
    public void storeStatesAndReset() {
        eventIndexStored = eventIndex;
        storedStartTimes_h = new ArrayList<>(startTimes_h);
        storedEndTimes_h = new ArrayList<>(endTimes_h);
        startTimes_h = new ArrayList<>(initialStartTimes_h);
        endTimes_h = new ArrayList<>(initialEndTimes_h);
        eventIndex = 0;
    }

    @Override
    public void restoreStates() {
        eventIndex = eventIndexStored;
        startTimes_h = new ArrayList<>(storedStartTimes_h);
        endTimes_h = new ArrayList<>(storedEndTimes_h);
    }

    @Override
    public String toString() {
        String outputString = "ActivityTrackerCooking: \n";
        outputString += "Based on CSV data with row index: " + csvRowIndex + "\n";
        return outputString;
    }

    // Setters
    public void setHob(EAConversionHob hob) {
        this.hob = hob;
    }

    // Getters
    public EAConversionHob getHob() {
        return this.hob;
    }
}
