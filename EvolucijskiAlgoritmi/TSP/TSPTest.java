import Utility.RandomUtils;
import algorithms.GA;
import problems.TSP;
import ui.TourVisualizer;

import java.io.BufferedWriter;
import java.io.IOException;
import java.awt.GraphicsEnvironment;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class TSPTest {

    private static final String TEAM_NAME = "Smarties";
    private static final List<TourVisualizer> OPEN_VISUALIZERS = new ArrayList<>();
    private static final int RUNS = 30;
    private static final int POPULATION_SIZE = 100;
    private static final double CROSSOVER_PROBABILITY = 0.8;
    private static final double MUTATION_PROBABILITY = 0.1;

    private static final String[] INSTANCES = {
            "bays29.tsp", "eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp"
    };
    private static final int[] DIMENSIONS = {29, 101, 280, 1002, 1389};

    public static void main(String[] args) throws IOException {
        String realObjective = optionValue(args, "--real");
        if (realObjective != null) {
            runRealProblem(args, realObjective);
            return;
        }

        boolean runAlgorithms = args != null
                && java.util.Arrays.asList(args).contains("--run");
        if (!runAlgorithms) {
            System.out.println("Algoritem ni bil zagnan. Za ponovni izris obstojecih podatkov:");
            System.out.println("  java TSPTest --replay <ime-primer.tsp>");
            System.out.println("Za nov zagon algoritma:");
            System.out.println("  java TSPTest --run");
            System.out.println("Za nov zagon in koncni izris najboljsih poti:");
            System.out.println("  java TSPTest --run --visualize");
            System.out.println("Za zagon posamezne instance s koncnim izrisom:");
            System.out.println("  java TSPTest --run --visualize --instance bays29.tsp");
            System.out.println("Za ponovni izris vseh shranjenih primerov:");
            System.out.println("  java TSPTest --replay-all");
            System.out.println("Za realni problem (razdalja ali cas):");
            System.out.println("  java TSPTest --real distance|time [--runs 30 --population 100 --crossover 0.8 --mutation 0.1 --visualize]");
            System.out.println("Za primerjavo nastavitev uporabite vec zagonov z razlicnimi parametri, npr.:");
            System.out.println("  java TSPTest --real distance --runs 30 --population 100 --crossover 0.8 --mutation 0.1");
            System.out.println("  java TSPTest --real distance --runs 30 --population 150 --crossover 0.9 --mutation 0.05");
            System.out.println("Za izris shranjene realne poti brez ponovnega zagona algoritma:");
            System.out.println("  java TSPTest --replay-real <ime-eksperimenta>");
            if (args != null) {
                java.util.List<String> arguments = java.util.Arrays.asList(args);
                if (arguments.contains("--replay-all")) {
                    replayAll();
                    return;
                }
                int realReplayIndex = arguments.indexOf("--replay-real");
                if (realReplayIndex >= 0) {
                    if (realReplayIndex + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing experiment name for --replay-real.");
                    }
                    replayReal(args[realReplayIndex + 1]);
                    return;
                }
                int replayIndex = arguments.indexOf("--replay");
                if (replayIndex >= 0) {
                    if (replayIndex + 1 >= args.length) {
                        System.err.println("Manjka ime primera, npr.: --replay bays29.tsp");
                        return;
                    }
                    replay(args[replayIndex + 1]);
                }
            }
            return;
        }

        Path resultsDirectory = Paths.get("results");
        Files.createDirectories(resultsDirectory);
        boolean visualize = args != null && (args.length > 0
                && (java.util.Arrays.asList(args).contains("--visualize")
                || java.util.Arrays.asList(args).contains("-v")));
        if (visualize) {
            requireGraphics();
        }

        String selectedInstance = null;
        if (args != null) {
            java.util.List<String> arguments = java.util.Arrays.asList(args);
            int instanceIndex = arguments.indexOf("--instance");
            if (instanceIndex >= 0) {
                if (instanceIndex + 1 >= args.length) {
                    System.err.println("Manjka ime primera, npr.: --instance bays29.tsp");
                    return;
                }
                selectedInstance = args[instanceIndex + 1];
            }
        }

        java.util.List<FinalTour> finalTours = new java.util.ArrayList<>();
        for (int instanceIndex = 0; instanceIndex < INSTANCES.length; instanceIndex++) {
            String instance = INSTANCES[instanceIndex];
            if (selectedInstance != null && !selectedInstance.equalsIgnoreCase(instance)) {
                continue;
            }
            int maxEvaluations = 1000 * DIMENSIONS[instanceIndex];
            Path resultsFile = resultsDirectory.resolve(TEAM_NAME + "_" + instance.replace(".tsp", ".txt"));
            try (BufferedWriter writer = Files.newBufferedWriter(resultsFile, StandardCharsets.UTF_8)) {
                TSP.Tour overallBest = null;
                TSP bestProblem = null;
                for (int run = 1; run <= RUNS; run++) {
                    TSP problem = new TSP(instance, maxEvaluations);
                    GA algorithm = new GA(POPULATION_SIZE, CROSSOVER_PROBABILITY, MUTATION_PROBABILITY);
                    TSP.Tour best = algorithm.execute(problem);

                    writer.write(Double.toString(best.getDistance()));
                    writer.newLine();
                    if (overallBest == null || best.getDistance() < overallBest.getDistance()) {
                        overallBest = best.clone();
                        bestProblem = problem;
                    }
                    System.out.println(instance + " run " + run + "/" + RUNS + ": " + best.getDistance());
                }
                saveTour(resultsDirectory.resolve(TEAM_NAME + "_"
                        + instance.replace(".tsp", "") + "_best.tour"), overallBest);
                if (visualize) {
                    finalTours.add(new FinalTour(instance, bestProblem, overallBest));
                }
            }

            System.out.println("Saved " + resultsFile);
        }

        RandomUtils.setSeedFromTime();
        if (visualize) {
            showFinalTours(finalTours);
        }
    }

    private static void runRealProblem(String[] args, String objective) throws IOException {
        String instance;
        if ("distance".equalsIgnoreCase(objective)) {
            instance = "direct4me_razdalja.tsp";
        } else if ("time".equalsIgnoreCase(objective)) {
            instance = "direct4me_cas.tsp";
        } else {
            throw new IllegalArgumentException("--real must be either 'distance' or 'time'.");
        }

        int runs = integerOption(args, "--runs", RUNS);
        int populationSize = integerOption(args, "--population", POPULATION_SIZE);
        double crossoverProbability = doubleOption(args, "--crossover", CROSSOVER_PROBABILITY);
        double mutationProbability = doubleOption(args, "--mutation", MUTATION_PROBABILITY);
        int maxEvaluations = integerOption(args, "--max-fes", 0);
        if (runs < 1 || populationSize < 2) {
            throw new IllegalArgumentException("--runs must be positive and --population must be at least 2.");
        }
        if (crossoverProbability < 0 || crossoverProbability > 1
                || mutationProbability < 0 || mutationProbability > 1) {
            throw new IllegalArgumentException("Crossover and mutation probabilities must be between 0 and 1.");
        }

        Path resultsDirectory = Paths.get("results");
        Files.createDirectories(resultsDirectory);
        TSP problemInfo = new TSP(instance, 0);
        if (maxEvaluations == 0) {
            maxEvaluations = 1000 * problemInfo.getCities().size();
        }
        if (maxEvaluations < 1) {
            throw new IllegalArgumentException("--max-fes must be positive.");
        }

        String instanceName = instance.replace(".tsp", "");
        String experimentName = TEAM_NAME + "_" + instanceName
                + "_runs" + runs
                + "_p" + populationSize
                + "_cr" + filenameNumber(crossoverProbability)
                + "_pm" + filenameNumber(mutationProbability)
                + "_fes" + maxEvaluations;
        Path resultsFile = resultsDirectory.resolve(experimentName + ".txt");
        TSP.Tour overallBest = null;
        boolean visualize = args != null && (java.util.Arrays.asList(args).contains("--visualize")
                || java.util.Arrays.asList(args).contains("-v"));
        if (visualize) {
            requireGraphics();
        }
        System.out.println("Real problem settings: objective=" + objective
                + ", runs=" + runs
                + ", population=" + populationSize
                + ", crossover=" + crossoverProbability
                + ", mutation=" + mutationProbability
                + ", maxFes=" + maxEvaluations);
        try (BufferedWriter writer = Files.newBufferedWriter(resultsFile, StandardCharsets.UTF_8)) {
            for (int run = 1; run <= runs; run++) {
                TSP problem = new TSP(instance, maxEvaluations);
                GA algorithm = new GA(populationSize, crossoverProbability, mutationProbability);
                TSP.Tour best = algorithm.execute(problem);
                writer.write(Double.toString(best.getDistance()));
                writer.newLine();
                if (overallBest == null || best.getDistance() < overallBest.getDistance()) {
                    overallBest = best.clone();
                }
                System.out.println(instance + " run " + run + "/" + runs + ": " + best.getDistance());
            }
        }

        saveTour(resultsDirectory.resolve(experimentName + "_best.tour"), overallBest);
        System.out.println("Saved " + resultsFile);
        if (visualize) {
            TSP displayProblem = new TSP(instance, 0);
            displayProblem.loadDisplayCoordinates(findCoordinateFile());
            TSP.Tour displayTour = displayProblem.loadTour(
                    resultsDirectory.resolve(experimentName + "_best.tour"));
            if (displayTour == null) {
                throw new IOException("Saved best route could not be loaded for visualization.");
            }
            TourVisualizer visualizer = TourVisualizer.create(instanceName);
            OPEN_VISUALIZERS.add(visualizer);
            visualizer.setProblem(displayProblem);
            visualizer.setBestTour(displayTour);
        }
        RandomUtils.setSeedFromTime();
    }

    private static String filenameNumber(double value) {
        return Double.toString(value).replace("-", "m").replace(".", "p");
    }

    private static String optionValue(String[] args, String option) {
        if (args == null) {
            return null;
        }
        java.util.List<String> arguments = java.util.Arrays.asList(args);
        int index = arguments.indexOf(option);
        if (index < 0) {
            return null;
        }
        if (index + 1 >= args.length || args[index + 1].startsWith("--")) {
            throw new IllegalArgumentException("Missing value for " + option + ".");
        }
        return args[index + 1];
    }

    private static int integerOption(String[] args, String option, int defaultValue) {
        String value = optionValue(args, option);
        return value == null ? defaultValue : Integer.parseInt(value);
    }

    private static double doubleOption(String[] args, String option, double defaultValue) {
        String value = optionValue(args, option);
        return value == null ? defaultValue : Double.parseDouble(value);
    }

    private static void replay(String instance) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Vizualizacija ni na voljo v sistemu brez graficne podlage.");
            return;
        }

        TSP problem = new TSP(instance, 0);
        if (!problem.hasCoordinates()) {
            System.err.println("Izbrani primer nima koordinat za izris.");
            return;
        }

        Path tourFile = Paths.get("results").resolve(TEAM_NAME + "_"
                + instance.replace(".tsp", "") + "_best.tour");
        try {
            TSP.Tour tour = problem.loadTour(tourFile);
            if (tour == null) {
                System.err.println("Shranjenih indeksov poti ni: " + tourFile);
                return;
            }
            TourVisualizer visualizer = TourVisualizer.create();
            OPEN_VISUALIZERS.add(visualizer);
            visualizer.setProblem(problem);
            visualizer.setBestTour(tour);
        } catch (IOException exception) {
            throw new RuntimeException("Ne morem prebrati shranjene poti: " + tourFile, exception);
        }
    }

    private static void replayAll() {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Vizualizacija ni na voljo v sistemu brez graficne podlage.");
            return;
        }

        int opened = 0;
        for (String instance : INSTANCES) {
            TSP problem = new TSP(instance, 0);
            if (!problem.hasCoordinates()) {
                continue;
            }

            Path tourFile = Paths.get("results").resolve(TEAM_NAME + "_"
                    + instance.replace(".tsp", "") + "_best.tour");
            try {
                TSP.Tour tour = problem.loadTour(tourFile);
                if (tour == null) {
                    continue;
                }
                TourVisualizer visualizer = TourVisualizer.create(instance);
                OPEN_VISUALIZERS.add(visualizer);
                visualizer.setProblem(problem);
                visualizer.setBestTour(tour);
                opened++;
            } catch (IOException exception) {
                throw new RuntimeException("Ne morem prebrati shranjene poti: " + tourFile, exception);
            }
        }
        if (opened == 0) {
            System.err.println("Ni shranjenih poti za ponovni izris vseh primerov.");
        }
    }

    private static void replayReal(String experimentName) throws IOException {
        requireGraphics();
        if (experimentName.contains("/") || experimentName.contains("\\")) {
            throw new IllegalArgumentException("Use an experiment name, not a path.");
        }
        String instance;
        if (experimentName.contains("direct4me_razdalja")) {
            instance = "direct4me_razdalja.tsp";
        } else if (experimentName.contains("direct4me_cas")) {
            instance = "direct4me_cas.tsp";
        } else {
            throw new IllegalArgumentException("Experiment name must identify a Direct4me distance or time result.");
        }

        TSP problem = new TSP(instance, 0);
        problem.loadDisplayCoordinates(findCoordinateFile());
        Path tourFile = Paths.get("results").resolve(experimentName + "_best.tour");
        TSP.Tour tour = problem.loadTour(tourFile);
        if (tour == null) {
            throw new IOException("Cannot load saved real-problem route: " + tourFile);
        }
        TourVisualizer visualizer = TourVisualizer.create(instance.replace(".tsp", ""));
        OPEN_VISUALIZERS.add(visualizer);
        visualizer.setProblem(problem);
        visualizer.setBestTour(tour);
    }

    private static void requireGraphics() {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("Visualization is unavailable in a headless environment.");
        }
    }

    private static Path findCoordinateFile() throws IOException {
        Path[] candidates = {
                Paths.get("GeolocateScript", "koordinate.csv"),
                Paths.get("..", "GeolocateScript", "koordinate.csv"),
                Paths.get("EvolucijskiAlgoritmi", "GeolocateScript", "koordinate.csv")
        };
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new IOException("Cannot locate GeolocateScript/koordinate.csv.");
    }

    private static void showFinalTours(java.util.List<FinalTour> tours) {
        for (FinalTour result : tours) {
            TourVisualizer visualizer = TourVisualizer.create(result.instance);
            OPEN_VISUALIZERS.add(visualizer);
            visualizer.setProblem(result.problem);
            visualizer.setBestTour(result.tour);
        }
    }

    private static final class FinalTour {
        private final String instance;
        private final TSP problem;
        private final TSP.Tour tour;

        private FinalTour(String instance, TSP problem, TSP.Tour tour) {
            this.instance = instance;
            this.problem = problem;
            this.tour = tour;
        }
    }

    private static void saveTour(Path tourFile, TSP.Tour tour) throws IOException {
        if (tour == null) {
            return;
        }

        StringBuilder indices = new StringBuilder();
        for (TSP.City city : tour.getPath()) {
            if (indices.length() > 0) {
                indices.append(' ');
            }
            indices.append(city.index);
        }
        Files.write(tourFile,
                (tour.getDistance() + System.lineSeparator() + indices + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
    }
}
