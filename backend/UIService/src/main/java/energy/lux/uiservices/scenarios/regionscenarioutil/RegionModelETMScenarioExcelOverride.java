package energy.lux.uiservices.scenarios.regionscenarioutil;

import energy.lux.engine.EnergyModel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * An ETM scenario that an Excel sheet adjusts: every cell of getExcelOverrideSheet that does not say ETM replaces what
 * the scenario takes from ETM. See ExcelRegionScenarioReader for the sheet layout, and ExcelScenarioOverrides for how
 * the values are applied.
 */
public abstract class RegionModelETMScenarioExcelOverride extends RegionModelETMScenario {

    /** Sheet sheetName of file, by convention RegionScenarios_{project}.xlsx in the project's data folder. */
    public record ExcelOverrideSheet(Path file, String sheetName) {

        public ExcelOverrideSheet {
            if (file == null || sheetName == null || sheetName.isBlank()) {
                throw new IllegalArgumentException("An Excel override sheet needs a file and a sheet name, got " + file + " and " + sheetName);
            }
        }
    }

    /** The Excel sheet whose filled-in cells override what this scenario takes from ETM. */
    public abstract ExcelOverrideSheet getExcelOverrideSheet();

    @Override
    public String getScenarioInfoDutch() {
        ExcelOverrideSheet sheet = getExcelOverrideSheet();
        return super.getScenarioInfoDutch() + (sheet == null ? "" : " Aangepast met Excel-blad " + sheet.sheetName() + ".");
    }

    @Override
    public String getScenarioInfoEnglish() {
        ExcelOverrideSheet sheet = getExcelOverrideSheet();
        return super.getScenarioInfoEnglish() + (sheet == null ? "" : " Adjusted with Excel sheet " + sheet.sheetName() + ".");
    }

    @Override
    protected ExcelScenarioOverrides readExcelOverrides(EnergyModel energyModel) {
        ExcelOverrideSheet sheet = getExcelOverrideSheet();
        if (sheet == null) {
            throw new IllegalStateException("Scenario " + getScenarioNameEnglish() + " gives no Excel override sheet");
        }
        try {
            return new ExcelRegionScenarioReader().read(sheet.file(), sheet.sheetName(), energyModel.Neighborhoods);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
