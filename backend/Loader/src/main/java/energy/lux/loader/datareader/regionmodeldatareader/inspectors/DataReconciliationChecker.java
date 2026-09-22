package energy.lux.loader.datareader.regionmodeldatareader.inspectors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import energy.lux.loader.datareader.regionmodeldatareader.RegionModelDataReader;
import energy.lux.loader.datareader.regionmodeldatareader.MunicipalityData;
import energy.lux.loader.datarecords.GCNeighbourhoodData;

/**
 * Checks that a gemeente's own totals match the sum of the same figures across the buurten that
 * belong to it. The link is rebuilt here from GCNeighbourhoodData.municipalityCode rather than
 * held on either record, so nothing has to be wired up at read time.
 *
 * Two totals are NOT checked, deliberately:
 *   - "cars" (personenautos_totaal): kerncijfers_gemeenten_{jaar}.csv has no such column at all
 *     (only bestelautos_totaal/vrachtautos_totaal are published at gemeente level) — there is
 *     nothing to reconcile against.
 *   - the per-household electricity/gas averages: those are per-connection AVERAGES, not buurt
 *     totals, so summing them across buurten produces nothing meaningful, and the gemeente file
 *     has no equivalent field to compare against anyway.
 *
 * The two checks use different tolerances because they have different expected sources of deviation:
 *   - electricityDemandTotal_kWh/gasDemandTotal_m3: two INDEPENDENTLY-published CBS/Klimaatmonitor
 *     figures (one at buurt level, one at gemeente level) — some real deviation is expected
 *     (rounding, suppression of small buurten for privacy, differing survey years), so
 *     ELEC_GAS_TOLERANCE is generous. A mismatch here reflects genuine source-data limitations,
 *     not a bug in this pipeline.
 *   - bestelautosTotal/vrachtautosTotal: the gemeente figure is a literal sum of this pipeline's
 *     own buurt-level estimates (see make_gemeenten_potentie_csv.py's laad_bedrijfswagens_gemeente()),
 *     so it should match near-exactly. A mismatch here likely means a real bug — e.g. not every
 *     buurt of that gemeente got loaded.
 *
 *     Historical note: this used to show a permanent Dordrecht (GM0505) mismatch caused by
 *     buurtcode BU05059997 — a CBS water buurt (harbour area, no resident population) — receiving
 *     a share of the RDW PC4 dasymetric distribution despite having no row in
 *     kerncijfers_buurten_{jaar}_met_geometrie.csv at all. Fixed in make_bedrijfswagens_csv.py by
 *     excluding every buurt where CBS' own "water" attribute isn't "NEE" from the target buurt
 *     layer before the overlay runs, so their share of each PC4 correctly redistributes to real,
 *     loadable buurten instead.
 *
 * A gemeente is only compared against the buurten that were actually loaded, so running this after
 * a filtered read reports every gemeente as short. Use it on a full (NBH access FULL) read.
 */
public final class DataReconciliationChecker {

    private DataReconciliationChecker() {}

    private static final double ELEC_GAS_RELATIVE_TOLERANCE = 0.10;   // 10% — independently-sourced figures, some deviation expected
    private static final double VEHICLE_RELATIVE_TOLERANCE  = 0.01;   // 1% — should be an exact bottom-up sum, rounding aside

    public static String check(List<MunicipalityData> municipalities, List<GCNeighbourhoodData> neighbourhoods) {
        Map<String, List<GCNeighbourhoodData>> byMunicipality = new LinkedHashMap<>();
        for (GCNeighbourhoodData nbh : neighbourhoods) {
            byMunicipality.computeIfAbsent(nbh.municipalityCode(), k -> new ArrayList<>()).add(nbh);
        }

        StringBuilder details = new StringBuilder();
        int problems = 0;

        for (MunicipalityData mun : municipalities) {
            List<GCNeighbourhoodData> own = byMunicipality.getOrDefault(RegionModelDataReader.normalizeGemeentecode(mun.municipalityCode()), List.of());
            if (own.isEmpty()) {
                details.append(String.format(Locale.ROOT, "  %s (%s): 0 loaded neighbourhoods%n", mun.municipalityCode(), mun.municipalityName()));
                problems++;
                continue;
            }

            double elecSum = 0.0, gasSum = 0.0;
            long vanSum = 0, truckSum = 0;
            for (GCNeighbourhoodData nbh : own) {
                elecSum += servicesElectricityDemand_kWh(nbh);
                gasSum += servicesGasDemand_m3(nbh);
                vanSum += nbh.total_nr_comp_vans() == null ? 0 : nbh.total_nr_comp_vans();
                truckSum += nbh.total_nr_comp_trucks() == null ? 0 : nbh.total_nr_comp_trucks();
            }

            problems += reportIfMismatch(details, mun, "electricityDemandTotal_kWh (GU)", mun.electricityDemandTotal_kWh(), elecSum, ELEC_GAS_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "gasDemandTotal_m3 (GU)", mun.gasDemandTotal_m3(), gasSum, ELEC_GAS_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "bestelautosTotal", mun.bestelautosTotal(), vanSum, VEHICLE_RELATIVE_TOLERANCE);
            problems += reportIfMismatch(details, mun, "vrachtautosTotal", mun.vrachtautosTotal(), truckSum, VEHICLE_RELATIVE_TOLERANCE);
        }

        String header = problems == 0
            ? String.format(Locale.ROOT, "OK: all %d municipalities reconcile within tolerance%n", municipalities.size())
            : String.format(Locale.ROOT, "FOUND %d mismatch(es) across %d municipalities:%n", problems, municipalities.size());
        return header + details;
    }

    /** GU = the services sectors, the same GI-RU grouping GCNeighbourhoodBuilder feeds the engine as p_nbServices. */
    private static double servicesElectricityDemand_kWh(GCNeighbourhoodData nbh) {
        return nbh.electricityDemandSectorGI_kWh() + nbh.electricityDemandSectorHJ_kWh() + nbh.electricityDemandSectorKL_kWh() + nbh.electricityDemandSectorMN_kWh() + nbh.electricityDemandSectorOQ_kWh() + nbh.electricityDemandSectorRU_kWh();
    }

    private static double servicesGasDemand_m3(GCNeighbourhoodData nbh) {
        return nbh.gasDemandSectorGI_m3() + nbh.gasDemandSectorHJ_m3() + nbh.gasDemandSectorKL_m3() + nbh.gasDemandSectorMN_m3() + nbh.gasDemandSectorOQ_m3() + nbh.gasDemandSectorRU_m3();
    }

    private static int reportIfMismatch(StringBuilder sb, MunicipalityData mun, String label, double munValue, double sumValue, double relativeTolerance) {
        double diff = Math.abs(munValue - sumValue);
        double tolerance = Math.max(1.0, Math.abs(munValue) * relativeTolerance); // floor of 1 unit so near-zero totals don't false-positive
        if (diff > tolerance) {
            sb.append(String.format(Locale.ROOT,
                "  %s (%s) %s: municipality=%.1f, sum(neighborhoods)=%.1f, diff=%.1f (%.1f%%)%n",
                mun.municipalityCode(), mun.municipalityName(), label,
                munValue, sumValue, diff, munValue == 0 ? 0.0 : diff / Math.abs(munValue) * 100.0));
            return 1;
        }
        return 0;
    }
}
