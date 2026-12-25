package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * HeatingPreferences
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class HeatingPreferences {
    /**
     * Default constructor
     */
    private double startOfDayTime_h = 8;
    private double startOfNightTime_h = 23;
    private double dayTimeSetPoint_degC = 20;
    private double nightTimeSetPoint_degC = 18;
    private double windowOpenSetpoint_degC = 25;
    private double maximumComfortTemperature_degC = dayTimeSetPoint_degC + 3;
    private double minimumComfortTemperature_degC = dayTimeSetPoint_degC - 2;

    public HeatingPreferences() {
    }

    public HeatingPreferences(
            double startOfDayTime_h,
            double startOfNightTime_h,
            double dayTimeSetPoint_degC,
            double nightTimeSetPoint_degC,
            double maximumComfortTemperature_degC,
            double minimumComfortTemperature_degC,
            double windowOpenSetpoint_degC
    ) {
        this.startOfDayTime_h = startOfDayTime_h;
        this.startOfNightTime_h = startOfNightTime_h;
        this.dayTimeSetPoint_degC = dayTimeSetPoint_degC;
        this.nightTimeSetPoint_degC = nightTimeSetPoint_degC;
        this.maximumComfortTemperature_degC = maximumComfortTemperature_degC;
        this.minimumComfortTemperature_degC = minimumComfortTemperature_degC;
        this.windowOpenSetpoint_degC = windowOpenSetpoint_degC;
    }

    public void setStartOfNightTime_h(double startOfNightTime_h) {
        this.startOfNightTime_h = startOfNightTime_h;
    }

    public void setDayTimeSetPoint_degC(double dayTimeSetPoint_degC) {
        this.dayTimeSetPoint_degC = dayTimeSetPoint_degC;
    }

    public void setNightTimeSetPoint_degC(double nightTimeSetPoint_degC) {
        this.nightTimeSetPoint_degC = nightTimeSetPoint_degC;
    }

    public void setMaximumComfortTemperature_degC(double maximumComfortTemperature_degC) {
        this.maximumComfortTemperature_degC = maximumComfortTemperature_degC;
    }

    public void setMinimumComfortTemperature_degC(double minimumComfortTemperature_degC) {
        this.minimumComfortTemperature_degC = minimumComfortTemperature_degC;
    }

    public double getStartOfNightTime_h() {
        return this.startOfNightTime_h;
    }

    public double getDayTimeSetPoint_degC() {
        return this.dayTimeSetPoint_degC;
    }

    public double getNightTimeSetPoint_degC() {
        return this.nightTimeSetPoint_degC;
    }

    public double getMaximumComfortTemperature_degC() {
        return this.maximumComfortTemperature_degC;
    }

    public double getMinimumComfortTemperature_degC() {
        return this.minimumComfortTemperature_degC;
    }

    public double getWindowOpenSetpoint_degc() {
        return this.windowOpenSetpoint_degC;
    }

    public double getCurrentPreferredTemperatureSetpoint_degC(double timeOfDay_h) {
        if (timeOfDay_h < getStartOfDayTime_h() || timeOfDay_h >= getStartOfNightTime_h()) {
            return getNightTimeSetPoint_degC();
        } else {
            return getDayTimeSetPoint_degC();
        }
    }

    @Override
    public String toString() {
        return "StartOfDayTime_h = "
                + this.startOfDayTime_h
                + ", StartOfNightTime_h = "
                + this.startOfNightTime_h
                + ", DayTimeSetPoint_degC = "
                + this.dayTimeSetPoint_degC
                + ", NightTimeSetPoint_degC = "
                + this.nightTimeSetPoint_degC
                + ", MaxComfortTemperature_degC = "
                + this.maximumComfortTemperature_degC
                + ", MinComfortTemperature_degC = "
                + this.minimumComfortTemperature_degC
                + ", WindowOpenSetpoint_degC = "
                + this.windowOpenSetpoint_degC;
    }

    // Setters
    public void setStartOfDayTime_h(double startOfDayTime_h) {
        this.startOfDayTime_h = startOfDayTime_h;
    }

    // Getters
    public double getStartOfDayTime_h() {
        return this.startOfDayTime_h;
    }
}
