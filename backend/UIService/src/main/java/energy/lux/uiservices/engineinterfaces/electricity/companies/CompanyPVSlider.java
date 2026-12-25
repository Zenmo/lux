package energy.lux.uiservices.engineinterfaces.electricity.companies;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class CompanyPVSlider implements I_InputDefImplementation {

    private static final double MIN_INSTALLABLE_PV_kWp = 0.25; // About the size of a single panel

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk deel van alle daken van de bedrijven zonnepanelen bevat. "
                + "Het aantal zonnepanelen voor een bedrijf wordt geschaald naar het dakoppervlak van het bedrijf. "
                + "De schuif weegt hierdoor niet alle bedrijven even zwaar. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";

    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all company roofs has solar panels. "
                + "The number of solar panels for a company is scaled to the roof area of that company. "
                + "Hence, the slider does not weigh every company equally. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.COMPANY_ROOFTOP_PV_PCT,
                "Bedrijven met PV op dak",
                "Companies with rooftop PV",
                "el_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> companiesPV_pct(m, getActiveCompanies(gcs)),
                (m, v, gcs) -> setCompaniesPV_pct(m, v, getActiveCompanies(gcs)),
                (m, gcs) -> companiesPVRange_pct(m, getActiveCompanies(gcs))
        );
    }

    // Reader
    /**
     The company PV percentage slider differs from the household PV slider. Different companies have different 'weights'
     The slider is the amount of installed kWp as a percentage of the 'potential'.
     */
    public static double companiesPV_pct(EnergyModel em, List<? extends GridConnection> companies) {
        PVCapacity pvCapacity = getCompanyPVCapacity(em, companies);
        return pvCapacity.PVPotential_kWp > 0 ? 100.0 * pvCapacity.installedPV_kWp / pvCapacity.PVPotential_kWp : 0;
    }

    // RangeReader
    public static double[] companiesPVRange_pct(EnergyModel em, List<? extends GridConnection> companies) {
        double initialInstalledPv_kWp = 0;
        for (GridConnection company : companies) {
            if (em.scenarioMapCurrent.get(company.uid) != null) {
                initialInstalledPv_kWp += CompanyPVUtil.pvAtStartup_kWp(company);
            }
        }
        PVCapacity pvCapacity = getCompanyPVCapacity(em, companies);
        double min = 0;
        if (pvCapacity.PVPotential_kWp > 0) {
            min = initialInstalledPv_kWp / pvCapacity.PVPotential_kWp * 100;
        }
        double max = max(100, companiesPV_pct(em, companies));
        return new double[] {min, max};
    }

    // Effect
    public static void setCompaniesPV_pct(
            EnergyModel em,
            double target_pct,
            List<? extends GridConnection> gcList
    ) {
        List<GCUtility> activeGCs = new ArrayList<>(CompanyPVUtil.getOrderedCollection(em)
            .stream()
            .filter(x -> x.isActive)
            .filter(gcList::contains)
            .toList()
        );
        PVCapacity totalPvCapacity = getCompanyPVCapacity(em, new ArrayList<>(activeGCs));
        double remaining_kWp = target_pct / 100 * totalPvCapacity.PVPotential_kWp - totalPvCapacity.installedPV_kWp;
        if (remaining_kWp > 0) {
            // add more PV
            for (GridConnection company : new ArrayList<>(activeGCs)) {
                PVCapacity companyPvCapacity = getCompanyPVCapacity(em, Collections.singletonList(company));
                double remainingPotential_kWp = min(
                        remaining_kWp,
                        companyPvCapacity.PVPotential_kWp - companyPvCapacity.installedPV_kWp
                );
                if (remainingPotential_kWp > MIN_INSTALLABLE_PV_kWp) {
                    remaining_kWp -= remainingPotential_kWp;
                    CompanyPVUtil.setCompanyPV_kWp(em, companyPvCapacity.installedPV_kWp + remainingPotential_kWp, company);
                }
                if (remaining_kWp <= MIN_INSTALLABLE_PV_kWp) {
                    return;
                }
            }
            // Log a warning here?
        } else {
            double toRemove_kWp = -remaining_kWp;
            // remove pv
            for (GCUtility company : new ArrayList<>(activeGCs)) {
                double installedPv_kWp = CompanyPVUtil.companyPV_kWp(company);
                if (installedPv_kWp > 0) {
                    double removedPv_kWp = min(toRemove_kWp, max(0, installedPv_kWp - CompanyPVUtil.pvAtStartup_kWp(company)));
                    toRemove_kWp -= removedPv_kWp;
                    CompanyPVUtil.setCompanyPV_kWp(em,installedPv_kWp - removedPv_kWp, company);
                }
                if (toRemove_kWp <= MIN_INSTALLABLE_PV_kWp) {
                    return;
                }
            }
            // Log a warning here?
        }
    }

    /**
     * This helper method calculates the installed PV and the PV potential in kWp.
     */
    private static PVCapacity getCompanyPVCapacity(EnergyModel em, List<? extends GridConnection> gcList) {
        double installedPV_kWp = 0.0;
        double PVPotential_kWp = 0.0;
        double averageEffectivePV_kWppm2 = em.averageGCData.averageRatioRoofPotentialPV() * em.averageGCData.averagePVPower_kWpm2();
        for (GridConnection gc : gcList) {
            double gcInstalledPV_kWp = CompanyPVUtil.companyPV_kWp(gc);
            installedPV_kWp += gcInstalledPV_kWp;
            PVPotential_kWp += max(CompanyPVUtil.pvAtStartup_kWp(gc), gc.roofSurfaceArea_m2 * averageEffectivePV_kWppm2);
        }
        return new PVCapacity(installedPV_kWp, PVPotential_kWp);
    }

    private record PVCapacity(double installedPV_kWp, double PVPotential_kWp) { }
}
