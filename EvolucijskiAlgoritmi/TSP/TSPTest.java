import Utility.ProjectFiles;
import Utility.RandomUtils;
import algorithms.GA;
import problems.TSP;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Naloga 4.1: 30 ponovitev na vsaki testni instanci, rezultati v results/Smarties_(instanca).txt.
 * Brez argumentov zažene vse instance, sicer samo naštete (npr. bays29.tsp eil101.tsp).
 */
public class TSPTest {

    static final String TEAM_NAME = "Smarties";
    static final int RUNS = 30;

    private static final String[] INSTANCES = {
            "bays29.tsp", "eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp"
    };

    public static void main(String[] args) throws IOException {
        RandomUtils.setSeedFromTime(); // za ponovljiv zagon (privzeto seme) zakomentiraj
        System.out.println("Seme: " + RandomUtils.getSeed());

        for (String instance : args.length > 0 ? args : INSTANCES) {
            List<String> results = new ArrayList<>();
            double sum = 0;
            double min = Double.MAX_VALUE;
            for (int run = 1; run <= RUNS; run++) {
                TSP problem = new TSP(instance, 0);
                problem.setMaxEvaluations(1000 * problem.getNumberOfCities());
                TSP.Tour best = new GA(100, 0.8, 0.1).execute(problem);

                results.add(Double.toString(best.getDistance()));
                sum += best.getDistance();
                min = Math.min(min, best.getDistance());
                System.out.println(instance + " " + run + "/" + RUNS + ": " + best.getDistance());
            }

            // zapišemo šele po vseh ponovitvah, da prekinjen zagon ne pokvari obstoječe datoteke
            Path file = ProjectFiles.resultsDirectory()
                    .resolve(TEAM_NAME + "_" + instance.replace(".tsp", ".txt"));
            Files.write(file, results, StandardCharsets.UTF_8);
            System.out.println(instance + ": min " + min + ", povprečje " + sum / RUNS + " -> " + file);
        }
    }
}
