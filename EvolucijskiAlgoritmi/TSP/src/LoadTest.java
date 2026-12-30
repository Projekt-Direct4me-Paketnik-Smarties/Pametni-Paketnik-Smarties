import problems.TSP;

/** Step 1 check: loads every .tsp file and prints what was read. */
public class LoadTest {

    public static void main(String[] args) {
        String[] files = {"eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp",
                "bays29.tsp", "direct4me_razdalja.tsp", "direct4me_cas.tsp"};

        for (String file : files) {
            TSP problem = new TSP(file, 0);
            int last = problem.getCities().size() - 1;
            System.out.println(problem.getName() + ": " + problem.getCities().size() + " cities");

            if (problem.getWeights() == null) {
                TSP.City first = problem.getCities().get(0);
                TSP.City end = problem.getCities().get(last);
                System.out.println("  first city (" + first.x + ", " + first.y + "), last city ("
                        + end.x + ", " + end.y + ")");
            } else {
                System.out.println("  weight 0 -> 1: " + problem.getWeights()[0][1]
                        + ", weight 1 -> 0: " + problem.getWeights()[1][0]
                        + ", weight last -> 0: " + problem.getWeights()[last][0]);
            }
        }
    }
}
