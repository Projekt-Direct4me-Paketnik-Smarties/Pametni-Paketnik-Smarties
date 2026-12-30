import Utility.ProjectFiles;
import Utility.RandomUtils;
import algorithms.GA;
import problems.TSP;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Naloga 4.3: najkrajša in najhitrejša pot med paketniki Direct4.me.
 * Najprej primerja nastavitve GA, nato z najboljšo izvede daljše iskanje.
 * Argument "razdalja" ali "cas" omeji zagon na eno matriko.
 */
public class RealProblem {

    // Lokalno iskanje 2-opt ni med operatorji iz navodil, a da krajše poti (razlaga v GA.setTwoOpt).
    // true: rezultati gredo v datoteke s pripono _2opt; false: strogo po navodilih, brez pripone.
    private static final boolean USE_TWO_OPT = true;

    private static final int[] POPULATIONS = {100, 1000, 3000};
    private static final double[] CROSSOVERS = {0.6, 0.8, 0.95};
    private static final double[] MUTATIONS = {0.1, 0.2, 0.4};

    private static final int TUNING_RUNS = 5;
    private static final int TUNING_EVALUATIONS = 5_000_000;
    private static final int FINAL_EVALUATIONS = 10_000_000;

    public static void main(String[] args) throws IOException {
        RandomUtils.setSeedFromTime();
        System.out.println("Seme: " + RandomUtils.getSeed());
        for (String metric : args.length > 0 ? args : new String[]{"razdalja", "cas"}) {
            solve(metric);
        }
    }

    private static void solve(String metric) throws IOException {
        String instance = "direct4me_" + metric;
        String output = TSPTest.TEAM_NAME + "_" + instance + (USE_TWO_OPT ? "_2opt" : "");
        Path results = ProjectFiles.resultsDirectory();

        // 1. primerjava parametrov
        List<String> table = new ArrayList<>();
        table.add("populacija;krizanje;mutacija;min;povprecje;std");
        double bestAverage = Double.MAX_VALUE;
        int popSize = 0;
        double cr = 0;
        double pm = 0;
        for (int p : POPULATIONS) {
            for (double c : CROSSOVERS) {
                for (double m : MUTATIONS) {
                    double[] distances = new double[TUNING_RUNS];
                    for (int run = 0; run < TUNING_RUNS; run++) {
                        distances[run] = run(instance, TUNING_EVALUATIONS, p, c, m).getDistance();
                    }
                    double average = Arrays.stream(distances).average().orElseThrow();
                    double variance = Arrays.stream(distances)
                            .map(d -> (d - average) * (d - average)).sum() / (TUNING_RUNS - 1);
                    String row = String.format(Locale.ROOT, "%d;%s;%s;%.0f;%.1f;%.1f", p, c, m,
                            Arrays.stream(distances).min().orElseThrow(), average, Math.sqrt(variance));
                    table.add(row);
                    System.out.println(instance + " " + row);
                    if (average < bestAverage) {
                        bestAverage = average;
                        popSize = p;
                        cr = c;
                        pm = m;
                    }
                }
            }
        }
        Files.write(results.resolve(output + "_parametri.csv"),
                table, StandardCharsets.UTF_8);

        // 2. daljše iskanje z najboljšo nastavitvijo
        System.out.println(instance + ": izbrano populacija=" + popSize + ", cr=" + cr + ", pm=" + pm);
        List<String> distances = new ArrayList<>();
        TSP.Tour best = null;
        for (int run = 1; run <= TSPTest.RUNS; run++) {
            TSP.Tour tour = run(instance, FINAL_EVALUATIONS, popSize, cr, pm);
            distances.add(Double.toString(tour.getDistance()));
            System.out.println(instance + " " + run + "/" + TSPTest.RUNS + ": " + tour.getDistance());
            if (best == null || tour.getDistance() < best.getDistance()) {
                best = tour;
            }
        }
        Files.write(results.resolve(output + ".txt"),
                distances, StandardCharsets.UTF_8);

        // 3. najboljša pot v berljivi obliki
        List<ProjectFiles.Locker> lockers = ProjectFiles.lockers();
        List<String> route = new ArrayList<>();
        route.add((metric.equals("cas") ? "Skupni čas [s]: " : "Skupna razdalja [m]: ") + best.getDistance());
        route.add("0 " + describe(lockers.get(0)));
        for (TSP.City city : best.getPath()) {
            route.add(city.index + " " + describe(lockers.get(city.index)));
        }
        route.add("0 " + describe(lockers.get(0)));
        Files.write(results.resolve(output + "_pot.txt"),
                route, StandardCharsets.UTF_8);
        System.out.println(instance + ": najboljša pot " + best.getDistance());
    }

    private static TSP.Tour run(String instance, int maxEvaluations, int popSize, double cr, double pm) {
        GA algorithm = new GA(popSize, cr, pm);
        algorithm.setTwoOpt(USE_TWO_OPT);
        return algorithm.execute(new TSP(instance + ".tsp", maxEvaluations));
    }

    private static String describe(ProjectFiles.Locker locker) {
        return locker.city + ", " + locker.address;
    }
}
