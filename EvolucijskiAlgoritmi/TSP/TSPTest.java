import Utility.RandomUtils;
import algorithms.GA;
import problems.TSP;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class TSPTest {

    private static final String TEAM_NAME = "Smarties";
    private static final int RUNS = 30;
    private static final int POPULATION_SIZE = 100;
    private static final double CROSSOVER_PROBABILITY = 0.8;
    private static final double MUTATION_PROBABILITY = 0.1;

    private static final String[] INSTANCES = {
            "bays29.tsp", "eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp"
    };
    private static final int[] DIMENSIONS = {29, 101, 280, 1002, 1389};

    public static void main(String[] args) throws IOException {
        Path resultsDirectory = Paths.get("results");
        Files.createDirectories(resultsDirectory);

        for (int instanceIndex = 0; instanceIndex < INSTANCES.length; instanceIndex++) {
            String instance = INSTANCES[instanceIndex];
            int maxEvaluations = 1000 * DIMENSIONS[instanceIndex];
            Path resultsFile = resultsDirectory.resolve(TEAM_NAME + "_" + instance.replace(".tsp", ".txt"));

            try (BufferedWriter writer = Files.newBufferedWriter(resultsFile, StandardCharsets.UTF_8)) {
                for (int run = 1; run <= RUNS; run++) {
                    TSP problem = new TSP(instance, maxEvaluations);
                    GA algorithm = new GA(POPULATION_SIZE, CROSSOVER_PROBABILITY, MUTATION_PROBABILITY);
                    TSP.Tour best = algorithm.execute(problem);

                    writer.write(Double.toString(best.getDistance()));
                    writer.newLine();
                    System.out.println(instance + " run " + run + "/" + RUNS + ": " + best.getDistance());
                }
            }

            System.out.println("Saved " + resultsFile);
        }

        RandomUtils.setSeedFromTime();
    }
}
