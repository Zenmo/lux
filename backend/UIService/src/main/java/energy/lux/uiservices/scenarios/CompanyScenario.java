package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.function.BiConsumer;

/**
 * The scenario buttons of the company screen. The declaration order is the order of the buttons: the screen
 * posts the position of the one that was pressed.
 */
public enum CompanyScenario {

    CURRENT(
            "Huidige situatie",
            "Zet de instellingen van dit bedrijf terug naar de huidige situatie. Dit omvat o.a. de huidige " +
                    "hoeveelheid zonnepanelen, het huidige verwarmingssysteem en het originele aantal en type voertuigen.",
            "Reset this company's settings to the current situation. This covers, among other things, the solar " +
                    "panels installed today, the current heating system and the original number and types of vehicles.",
            CompanyScenarioEffects::applyCurrentToCompany
    ),
    FUTURE(
            "Toekomstplannen",
            "Pas de toekomstplannen van dit bedrijf toe zoals ze in de enquête zijn ingevuld. Dit omvat o.a. de " +
                    "toekomstige zonnepanelen, het nieuwe verwarmingssysteem en de elektrificatie van de voertuigvloot.",
            "Apply the future plans of this company as entered in the survey. This covers, among other things, the " +
                    "future solar panels, the new heating system and the electrification of the vehicle fleet.",
            CompanyScenarioEffects::applyFutureToCompany
    );

    private final String scenarioNameDutch;
    private final String scenarioInfoDutch;
    private final String scenarioInfoEnglish;
    private final BiConsumer<EnergyModel, GridConnection> effect;

    CompanyScenario(String scenarioNameDutch, String scenarioInfoDutch, String scenarioInfoEnglish,
                    BiConsumer<EnergyModel, GridConnection> effect) {
        this.scenarioNameDutch = scenarioNameDutch;
        this.scenarioInfoDutch = scenarioInfoDutch;
        this.scenarioInfoEnglish = scenarioInfoEnglish;
        this.effect = effect;
    }

    public String getScenarioNameDutch() { return scenarioNameDutch; }
    public String getScenarioInfoDutch() { return scenarioInfoDutch; }
    public String getScenarioInfoEnglish() { return scenarioInfoEnglish; }

    public void applyScenario(EnergyModel energyModel, GridConnection gc) {
        effect.accept(energyModel, gc);
    }
}
