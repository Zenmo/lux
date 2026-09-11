package energy.lux.loader.datareader.regionmodeldatareader;

import java.util.Locale;
import java.util.Map;

/**
 * Checks that J_Municipality's own totals match the sum of the same figures
 * across its linked J_Neighborhood.getNeighborhoods() (populated by
 * NeighborhoodRowParser's municipalitiesByCode linking — see its class
 * comment). Run this after f_loadNeighborhoods() so that linking has happened.
 *
 * Two totals were NOT included here, deliberately:
 *   - "cars" (personenautos_totaal): kerncijfers_gemeenten_{jaar}.csv has no
 *     such column at all (only bestelautos_totaal/vrachtautos_totaal are
 *     published at gemeente level) — there is nothing to reconcile against.
 *   - J_Neighborhood.electricityConsumption_kWh/gasConsumption_m3: these come from
 *     CBS's gemiddelde_elektriciteitslevering/gemiddeld_aardgasverbruik,
 *     which are per-connection AVERAGES, not buurt totals — summing them
 *     across neighbourhoods doesn't produce a meaningful total, and
 *     J_Municipality has no equivalent field to compare against anyway (its
 *     electricityDemandTotal_kWh/gasDemandTotal_m3 are sector/business demand, a
 *     different measurement — see the two checks below).
 *
 * The two checks use different tolerances because they have different
 * expected sources of deviation:
 *   - electricityDemandTotal_kWh/gasDemandTotal_m3: two INDEPENDENTLY-published CBS/
 *     Klimaatmonitor figures (one at buurt level, one at gemeente level) —
 *     some real deviation is expected (rounding, suppression of small
 *     buurten for privacy, differing survey years), so ELEC_GAS_TOLERANCE is
 *     generous. A mismatch here reflects genuine source-data limitations,
 *     not a bug in this pipeline.
 *   - bestelautosTotal/vrachtautosTotal: the gemeente figure is a literal sum
 *     of this pipeline's own buurt-level estimates (see
 *     make_gemeenten_potentie_csv.py's laad_bedrijfswagens_gemeente()), so it
 *     should match near-exactly. A mismatch here likely means a real bug —
 *     e.g. not every buurt of that gemeente got loaded (gemeenteCodes
 *     mismatch between the neighborhoods and municipalities loads).
 *
 *     Historical note: this used to show a permanent Dordrecht (GM0505)
 *     mismatch caused by buurtcode BU05059997 — a CBS water buurt (harbour
 *     area, no resident population) — receiving a share of the RDW PC4
 *     dasymetric distribution despite having no row in kerncijfers_buurten_
 *     {jaar}_met_geometrie.csv at all. Fixed in make_bedrijfswagens_csv.py by
 *     excluding every buurt where CBS' own "water" attribute isn't "NEE"
 *     (water buurten and "Buitenland") from the target buurt layer before the
 *     overlay runs, so their share of each PC4 correctly redistributes to
 *     real, loadable buurten instead.
 */
public final class DataReconciliationChecker {

    private DataReconciliationChecker() {}

    private static final double ELEC_GAS_RELATIVE_TOLERANCE = 0.10;   // 10% — independently-sourced figures, some deviation expected
    private static final double VEHICLE_RELATIVE_TOLERANCE  = 0.01;   // 1% — should be an exact bottom-up sum, rounding aside

    public static String check(Map<String, J_Municipality> municipalities) {
        StringBuilder details = new StringBuilder();
        int problems = 0;

        for (J_Municipality mun : municipalities.values()) {
            double elecSum = 0.0, gasSum = 0.0;
            long vanSum = 0, truckSum = 0;

            for (J_Neighborhood nbh : mun.getNeighborhoods()) {
                elecSum  += nbh.getElectricityDemandGU_kWh();
                gasSum   += nbh.getGasDemandGU_m3();
                vanSum   += nbh.getNbOfVansTotal();
                truckSum += nbh.getNbOfTrucksTotal();
            }

            if (mun.getNeighborhoods().isEmpty()) {
                details.append(String.format(Locale.ROOT,
                    "  %s (%s): 0 linked neighborhoods — check municipalitiesByCode linking%n",
                    mun.getMunicipalityCode(), mun.getMunicipalityName()));
                problems++;
                continue;
            }

            problems += reportIfMismatch(details, mun, "electricityDemandTotal_kWh (GU)",
                mun.getElectricityDemandTotal_kWh(), elecSum, ELEC_GAS_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "gasDemandTotal_m3 (GU)",
                mun.getGasDemandTotal_m3(), gasSum, ELEC_GAS_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "bestelautosTotal",
                mun.getBestelautosTotal(), vanSum, VEHICLE_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "vrachtautosTotal",
                mun.getVrachtautosTotal(), truckSum, VEHICLE_RELATIVE_TOLERANCE);
        }

        String header = problems == 0
            ? String.format(Locale.ROOT, "OK: all %d municipalities reconcile within tolerance%n", municipalities.size())
            : String.format(Locale.ROOT, "FOUND %d mismatch(es) across %d municipalities:%n", problems, municipalities.size());
        return header + details;
    }

    private static int reportIfMismatch(StringBuilder sb, J_Municipality mun, String label,
                                         double munValue, double sumValue, double relativeTolerance) {
        double diff = Math.abs(munValue - sumValue);
        double tolerance = Math.max(1.0, Math.abs(munValue) * relativeTolerance); // floor of 1 unit so near-zero totals don't false-positive
        if (diff > tolerance) {
            sb.append(String.format(Locale.ROOT,
                "  %s (%s) %s: municipality=%.1f, sum(neighborhoods)=%.1f, diff=%.1f (%.1f%%)%n",
                mun.getMunicipalityCode(), mun.getMunicipalityName(), label,
                munValue, sumValue, diff, munValue == 0 ? 0.0 : diff / Math.abs(munValue) * 100.0));
            return 1;
        }
        return 0;
    }
}
