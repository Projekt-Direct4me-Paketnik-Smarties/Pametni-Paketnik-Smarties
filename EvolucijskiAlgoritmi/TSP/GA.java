package algorithms;

import Utility.RandomUtils;
import problems.TSP;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Genetski algoritem za TSP: elitizem, turnirska selekcija, PMX in mutacija z zamenjavo (swap).
 */
public class GA {

    /** Obvestilo ob vsakem izboljšanju najboljšega posameznika (uporablja ga sprotni izris). */
    public interface BestListener {
        void onNewBest(TSP.Tour best, int evaluations);
    }

    int popSize;
    double cr; //crossover probability
    double pm; //mutation probability

    ArrayList<TSP.Tour> population;
    ArrayList<TSP.Tour> offspring;

    private TSP.Tour best;
    private BestListener listener;
    private volatile boolean stopped;
    private boolean twoOpt; // privzeto izklopljeno: samo operatorji iz navodil naloge

    public GA(int popSize, double cr, double pm) {
        if (popSize < 3) {
            throw new IllegalArgumentException("Velikost populacije mora biti vsaj 3.");
        }
        if (!(cr >= 0 && cr <= 1 && pm >= 0 && pm <= 1) || cr + pm == 0) {
            throw new IllegalArgumentException("Verjetnosti morata biti med 0 in 1 in ne obe 0.");
        }
        this.popSize = popSize;
        this.cr = cr;
        this.pm = pm;
    }

    public void setBestListener(BestListener listener) {
        this.listener = listener;
    }

    /**
     * Vklopi lokalno iskanje 2-opt (glej {@link #improveWithTwoOpt}).
     * 2-opt NI med operatorji, ki jih zahtevajo navodila (elitizem, turnir, PMX, swap), zato je izklopljen
     * in se pri testnih problemih (4.1) ne uporablja. Namenjen je realnemu problemu (4.3), kjer iščemo čim
     * krajšo pot. O tem, ali ga obdržimo, se še odločimo.
     */
    public void setTwoOpt(boolean twoOpt) {
        this.twoOpt = twoOpt;
    }

    /** Predčasno ustavi iskanje; execute() vrne do takrat najboljšo pot. */
    public void stop() {
        stopped = true;
    }

    public TSP.Tour execute(TSP problem) {
        population = new ArrayList<>();
        offspring = new ArrayList<>();
        best = null;

        for (int i = 0; i < popSize && hasBudget(problem); i++) {
            TSP.Tour newTour = problem.generateTour();
            evaluate(problem, newTour);
            population.add(newTour);
        }

        TSP.Tour locallyOptimal = null;
        while (hasBudget(problem)) {
            // vsakega novega najboljšega enkrat izboljšamo z 2-opt, preden postane elita
            if (twoOpt && best != locallyOptimal) {
                improveWithTwoOpt(problem, best.clone());
                locallyOptimal = best;
            }

            // elitizem: najboljši se nespremenjen prenese v naslednjo generacijo
            offspring.add(best.clone());

            while (offspring.size() < popSize) {
                TSP.Tour parent1 = tournamentSelection();
                TSP.Tour parent2 = tournamentSelection();
                while (parent2 == parent1) {
                    parent2 = tournamentSelection();
                }

                if (RandomUtils.nextDouble() < cr) {
                    TSP.Tour[] children = pmx(parent1, parent2);
                    offspring.add(children[0]);
                    if (offspring.size() < popSize)
                        offspring.add(children[1]);
                } else {
                    offspring.add(parent1.clone());
                    if (offspring.size() < popSize)
                        offspring.add(parent2.clone());
                }
            }

            // indeks 0 je elita, zato je ne mutiramo
            for (int i = 1; i < popSize; i++) {
                if (RandomUtils.nextDouble() < pm) {
                    swapMutation(offspring.get(i));
                }
            }

            // ovrednotimo samo spremenjene (križane in mutirane) potomce
            for (int i = 1; i < popSize && hasBudget(problem); i++) {
                if (!offspring.get(i).isEvaluated()) {
                    evaluate(problem, offspring.get(i));
                }
            }

            population = new ArrayList<>(offspring);
            offspring.clear();
        }
        return best;
    }

    private boolean hasBudget(TSP problem) {
        return !stopped && problem.getNumberOfEvaluations() < problem.getMaxEvaluations();
    }

    private void evaluate(TSP problem, TSP.Tour tour) {
        problem.evaluate(tour);
        if (best == null || tour.getDistance() < best.getDistance()) {
            best = tour.clone();
            if (listener != null) {
                listener.onNewBest(best, problem.getNumberOfEvaluations());
            }
        }
    }

    /**
     * Lokalno iskanje 2-opt: obrne odsek poti [left, right] in spremembo obdrži le, če je pot krajša.
     * S tem zamenja dve povezavi, kar odpravi križanja, ki jih swap mutacija le redko odstrani.
     * Ponavlja, dokler obstaja izboljšava. Vsak poskus je polno ovrednotenje in se šteje v maxFes;
     * celotno pot računamo zato, ker so pri asimetrični matriki (ATSP) obrnjene povezave drugače dolge.
     */
    private void improveWithTwoOpt(TSP problem, TSP.Tour tour) {
        TSP.City[] path = tour.getPath();
        boolean improved = true;
        while (improved) {
            improved = false;
            for (int left = 0; left < path.length - 1; left++) {
                for (int right = left + 1; right < path.length; right++) {
                    if (!hasBudget(problem)) {
                        return;
                    }
                    double before = tour.getDistance();
                    reverse(path, left, right);
                    evaluate(problem, tour);
                    if (tour.getDistance() < before) {
                        improved = true;
                    } else {
                        reverse(path, left, right);
                        tour.setDistance(before);
                    }
                }
            }
        }
    }

    private static void reverse(TSP.City[] path, int left, int right) {
        for (; left < right; left++, right--) {
            TSP.City city = path[left];
            path[left] = path[right];
            path[right] = city;
        }
    }

    private void swapMutation(TSP.Tour off) {
        int length = off.getPath().length;
        int first = RandomUtils.nextInt(length);
        int second = RandomUtils.nextInt(length);
        while (second == first) {
            second = RandomUtils.nextInt(length);
        }
        TSP.City city = off.getPath()[first];
        off.setCity(first, off.getPath()[second]);
        off.setCity(second, city);
    }

    private TSP.Tour[] pmx(TSP.Tour parent1, TSP.Tour parent2) {
        int length = parent1.getPath().length;
        int a = RandomUtils.nextInt(length);
        int b = RandomUtils.nextInt(length);
        int left = Math.min(a, b);
        int right = Math.max(a, b);
        return new TSP.Tour[]{
                pmxChild(parent1, parent2, left, right),
                pmxChild(parent2, parent1, left, right)
        };
    }

    /** Odsek [left, right] pride iz segmentParent, ostalo iz fillParent; podvojena mesta razreši preslikava. */
    private TSP.Tour pmxChild(TSP.Tour segmentParent, TSP.Tour fillParent, int left, int right) {
        TSP.City[] segment = segmentParent.getPath();
        TSP.City[] fill = fillParent.getPath();

        // positionInSegment[mesto] = položaj mesta v odseku ali -1 (path ne vsebuje začetnega mesta, zato +1)
        int[] positionInSegment = new int[segment.length + 1];
        Arrays.fill(positionInSegment, -1);
        for (int i = left; i <= right; i++) {
            positionInSegment[segment[i].index] = i;
        }

        TSP.Tour child = segmentParent.clone();
        for (int i = 0; i < segment.length; i++) {
            if (i >= left && i <= right) {
                continue;
            }
            TSP.City city = fill[i];
            while (positionInSegment[city.index] >= 0) {
                city = fill[positionInSegment[city.index]];
            }
            child.setCity(i, city);
        }
        return child;
    }

    private TSP.Tour tournamentSelection() {
        int first = RandomUtils.nextInt(population.size());
        int second = RandomUtils.nextInt(population.size());
        while (second == first) {
            second = RandomUtils.nextInt(population.size());
        }
        TSP.Tour a = population.get(first);
        TSP.Tour b = population.get(second);
        return a.getDistance() <= b.getDistance() ? a : b;
    }
}
