package energy.lux.engine;

import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * ProfileForecaster
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class ProfileForecaster {
    private String name = "";
    private ProfilePointer profilePointer;
    private double forecastTime_h = 0;
    private double timeStep_h = 0;
    private double currentForecast = 0;

    /**
     * Default constructor
     */
    public ProfileForecaster() {
    }

    public ProfileForecaster(
            String forecastName,
            ProfilePointer profilePointer,
            double forecastTime_h,
            double currentTime_h,
            double timeStep_h
    ) {
        if (forecastName == null) {
            this.name = profilePointer.getName() + " " + forecastTime_h + " h";
        } else {
            this.name = forecastName;
        }
        this.profilePointer = profilePointer;
        this.forecastTime_h = forecastTime_h;
        this.timeStep_h = timeStep_h;
        this.initializeForecast(currentTime_h);
    }

    public void initializeForecast(double currentTime_h) {
        this.currentForecast = 0;
        for (double time_h = currentTime_h; time_h < currentTime_h + this.forecastTime_h; time_h += this.timeStep_h) {
            this.currentForecast += this.profilePointer.getValue(time_h) / (this.forecastTime_h / this.timeStep_h);
        }
    }

    public void updateForecast(double time_h) {
        this.currentForecast += (this.profilePointer.getValue(time_h + this.forecastTime_h) - this.profilePointer.getValue(
                time_h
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
