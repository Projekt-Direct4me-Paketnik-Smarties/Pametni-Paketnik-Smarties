import Utility.RandomUtils;
import algorithms.GA;
import problems.TSP;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Task 4.1: 30 runs on every test problem. Arguments (optional): only these problems, e.g. bays29.tsp */
public class TSPTest {

    static final String TEAM = "Smarties";
    static final int RUNS = 30;

    public static void main(String[] args) throws IOException {
        String[] files = {"bays29.tsp", "eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp"};
        if (args.length > 0) {
            files = args;
        }

        RandomUtils.setSeedFromTime(); // comment this out to use the default seed (same results every time)
        System.out.println("Seed: " + RandomUtils.getSeed());

        for (String file : files) {
            List<String> results = new ArrayList<>();
            for (int run = 1; run <= RUNS; run++) {
                TSP problem = new TSP(file, 0);
                problem.setMaxEvaluations(1000 * problem.getCities().size());
                GA ga = new GA(100, 0.8, 0.1);
                TSP.Tour best = ga.execute(problem);

                results.add(String.valueOf(best.getDistance()));
                System.out.println(file + " run " + run + ": " + best.getDistance());
            }
            save(TEAM + "_" + file.replace(".tsp", ".txt"), results);
        }
    }

    /** Writes the lines into a file in the folder results. */
    static void save(String fileName, List<String> lines) throws IOException {
        // results always go into the folder TSP, also if the program is started in the repository root
        Path project = Paths.get("EvolucijskiAlgoritmi/TSP");
        if (!Files.exists(project)) {
            project = Paths.get("");
        }
        Path folder = Files.createDirectories(project.resolve("results"));
        Path file = folder.resolve(fileName);
        Files.write(file, lines);
        System.out.println("Saved " + file.toAbsolutePath());
    }
}
