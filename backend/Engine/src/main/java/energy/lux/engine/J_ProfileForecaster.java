package energy.lux.engine;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * J_ProfileForecaster
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_ProfileForecaster {
    private String name = "";
    private J_ProfilePointer profilePointer;
    private double forecastTime_h = 0;
    private double timeStep_h = 0;
    private double currentForecast = 0;

    /**
     * Default constructor
     */
    public J_ProfileForecaster() {
    }

    public J_ProfileForecaster(
            String forecastName,
            J_ProfilePointer pp,
            double forecastTime_h,
            double currentTime_h,
            double timeStep_h
    ) {
        if (forecastName == null) {
            this.name = pp.getName() + " " + forecastTime_h + " h";
        } else {
            this.name = forecastName;
        }
        this.profilePointer = pp;
        this.forecastTime_h = forecastTime_h;
        this.timeStep_h = timeStep_h;
        this.initializeForecast(currentTime_h);
    }

    public void initializeForecast(double currentTime_h) {
        this.currentForecast = 0;
        // Counted in whole steps rather than by adding the step up: for a step no double holds exactly, such as
        // one minute, adding it up drifts and can run one step too many. For 0.25 h both give the same times.
        long numberOfSteps = (long) Math.ceil(this.forecastTime_h / this.timeStep_h - 1e-9);
        for (long step = 0; step < numberOfSteps; step++) {
            double t_h = currentTime_h + step * this.timeStep_h;
            this.currentForecast += this.profilePointer.getValue(t_h) / (this.forecastTime_h / this.timeStep_h);
        }
    }

    public void updateForecast(double t_h) {
        this.currentForecast += (this.profilePointer.getValue(t_h + this.forecastTime_h) - this.profilePointer.getValue(
                t_h
        )) / (this.forecastTime_h / this.timeStep_h);
    }

    public double getForecast() {
        return this.currentForecast;
    }

    public String getName() {
        return this.name;
    }

    public double getForecastTime_h() {
        return this.forecastTime_h;
    }

    @Override
    public String toString() {
        return "forecast name: " + this.name + ", current forecast: " + this.currentForecast;
    }
}
