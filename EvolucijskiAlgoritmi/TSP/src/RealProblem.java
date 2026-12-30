import Utility.RandomUtils;
import algorithms.GA;
import problems.Locker;
import problems.TSP;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Task 4.3: the shortest and the fastest route between all Direct4.me lockers.
 * Argument (optional): direct4me_razdalja or direct4me_cas, to solve only one of them.
 */
public class RealProblem {

    static final int TEST_RUNS = 5;
    static final int TEST_EVALUATIONS = 5_000_000;
    static final int FINAL_EVALUATIONS = 10_000_000;

    public static void main(String[] args) throws IOException {
        String[] names = {"direct4me_razdalja", "direct4me_cas"};
        if (args.length > 0) {
            names = args;
        }

        RandomUtils.setSeedFromTime();
        System.out.println("Seed: " + RandomUtils.getSeed());

        for (String name : names) {
            solve(name);
        }
    }

    static void solve(String name) throws IOException {
        // 1. try different parameters and remember those with the best average
        int bestPopSize = 0;
        double bestCr = 0, bestPm = 0;
        double bestAverage = Double.MAX_VALUE;
        List<String> table = new ArrayList<>();
        table.add("population;crossover;mutation;best;average");

        for (int popSize : new int[]{100, 1000, 3000}) {
            for (double cr : new double[]{0.6, 0.8, 0.95}) {
                for (double pm : new double[]{0.1, 0.2, 0.4}) {
                    double sum = 0;
                    double min = Double.MAX_VALUE;
                    for (int run = 0; run < TEST_RUNS; run++) {
                        double distance = run(name, TEST_EVALUATIONS, popSize, cr, pm).getDistance();
                        sum += distance;
                        min = Math.min(min, distance);
                    }
                    double average = sum / TEST_RUNS;
                    table.add(String.format(Locale.ROOT, "%d;%s;%s;%.0f;%.1f", popSize, cr, pm, min, average));
                    System.out.println(name + " " + table.get(table.size() - 1));

                    if (average < bestAverage) {
                        bestAverage = average;
                        bestPopSize = popSize;
                        bestCr = cr;
                        bestPm = pm;
                    }
                }
            }
        }
        TSPTest.save(TSPTest.TEAM + "_" + name + "_parameters.csv", table);

        // 2. longer runs with the best parameters
        System.out.println(name + " chosen: " + bestPopSize + ", " + bestCr + ", " + bestPm);
        List<String> results = new ArrayList<>();
        TSP.Tour best = null;
        for (int run = 1; run <= TSPTest.RUNS; run++) {
            TSP.Tour tour = run(name, FINAL_EVALUATIONS, bestPopSize, bestCr, bestPm);
            results.add(String.valueOf(tour.getDistance()));
            System.out.println(name + " run " + run + ": " + tour.getDistance());
            if (best == null || tour.getDistance() < best.getDistance()) {
                best = tour;
            }
        }
        TSPTest.save(TSPTest.TEAM + "_" + name + ".txt", results);

        // 3. the best route with names of the lockers
        List<Locker> lockers = Locker.loadAll();
        List<String> route = new ArrayList<>();
        route.add("Total: " + best.getDistance() + (name.equals("direct4me_cas") ? " s" : " m"));
        route.add(describe(lockers, 0));
        for (TSP.City city : best.getPath()) {
            route.add(describe(lockers, city.index));
        }
        route.add(describe(lockers, 0));
        TSPTest.save(TSPTest.TEAM + "_" + name + "_route.txt", route);
    }

    static TSP.Tour run(String name, int maxEvaluations, int popSize, double cr, double pm) {
        return new GA(popSize, cr, pm).execute(new TSP(name + ".tsp", maxEvaluations));
    }

    static String describe(List<Locker> lockers, int index) {
        return index + " " + lockers.get(index).city + ", " + lockers.get(index).address;
    }
}
