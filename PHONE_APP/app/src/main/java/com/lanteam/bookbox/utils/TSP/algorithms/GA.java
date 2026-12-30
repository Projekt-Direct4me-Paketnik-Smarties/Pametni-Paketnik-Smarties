package com.lanteam.bookbox.utils.TSP.algorithms;

import com.lanteam.bookbox.utils.TSP.Utility.RandomUtils;
import com.lanteam.bookbox.utils.TSP.problems.TSP;

import java.util.ArrayList;
import java.util.Arrays;

public class GA {

    /** Called every time the algorithm finds a better tour (used for live drawing). */
    public interface BestListener {
        void newBest(TSP.Tour best, int evaluations);
    }

    int popSize;
    double cr; //crossover probability
    double pm; //mutation probability

    ArrayList<TSP.Tour> population;
    ArrayList<TSP.Tour> offspring;

    TSP.Tour best;
    BestListener listener;
    volatile boolean stopped;

    public GA(int popSize, double cr, double pm) {
        if (popSize < 3 || cr < 0 || cr > 1 || pm < 0 || pm > 1 || cr + pm == 0) {
            throw new IllegalArgumentException("Population must be at least 3, probabilities between 0 and 1 (not both 0).");
        }
        this.popSize = popSize;
        this.cr = cr;
        this.pm = pm;
    }

    public void setBestListener(BestListener listener) {
        this.listener = listener;
    }

    /** Ends the search early; execute() then returns the best tour found so far. */
    public void stop() {
        stopped = true;
    }

    public TSP.Tour execute(TSP problem) {
        population = new ArrayList<>();
        offspring = new ArrayList<>();
        best = null;

        // first generation: random tours
        for (int i = 0; i < popSize && canContinue(problem); i++) {
            TSP.Tour newTour = problem.generateTour();
            evaluate(problem, newTour);
            population.add(newTour);
        }

        while (canContinue(problem)) {

            // elitism: the best tour goes unchanged into the next generation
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

            // start at 1, so that the elite at index 0 is not mutated
            for (int i = 1; i < popSize; i++) {
                if (RandomUtils.nextDouble() < pm) {
                    swapMutation(offspring.get(i));
                }
            }

            // evaluate only the tours that were changed by crossover or mutation
            for (int i = 1; i < popSize && canContinue(problem); i++) {
                if (!offspring.get(i).isEvaluated()) {
                    evaluate(problem, offspring.get(i));
                }
            }

            population = new ArrayList<>(offspring);
            offspring.clear();
        }
        return best;
    }

    private boolean canContinue(TSP problem) {
        return !stopped && problem.getNumberOfEvaluations() < problem.getMaxEvaluations();
    }

    /** Evaluates the tour and remembers it if it is the best so far. */
    private void evaluate(TSP problem, TSP.Tour tour) {
        problem.evaluate(tour);
        if (best == null || tour.getDistance() < best.getDistance()) {
            best = tour.clone();
            if (listener != null) {
                listener.newBest(best, problem.getNumberOfEvaluations());
            }
        }
    }

    /** Swaps two different randomly chosen cities. */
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

    /** Partially Mapped Crossover: creates two children from two parents. */
    private TSP.Tour[] pmx(TSP.Tour parent1, TSP.Tour parent2) {
        int length = parent1.getPath().length;
        int a = RandomUtils.nextInt(length);
        int b = RandomUtils.nextInt(length);
        int left = Math.min(a, b);
        int right = Math.max(a, b);

        return new TSP.Tour[]{
                createChild(parent1, parent2, left, right),
                createChild(parent2, parent1, left, right)
        };
    }

    /** The child gets positions left..right from segmentParent and all others from otherParent. */
    private TSP.Tour createChild(TSP.Tour segmentParent, TSP.Tour otherParent, int left, int right) {
        TSP.City[] segment = segmentParent.getPath();
        TSP.City[] other = otherParent.getPath();

        // position[city] = where in the segment the city is, or -1 if it is not in the segment
        int[] position = new int[segment.length + 1];
        Arrays.fill(position, -1);
        for (int i = left; i <= right; i++) {
            position[segment[i].index] = i;
        }

        TSP.Tour child = segmentParent.clone();
        for (int i = 0; i < segment.length; i++) {
            if (i >= left && i <= right) {
                continue; // the segment was already copied with clone()
            }
            // if the city is already in the segment, follow the mapping to one that is not
            TSP.City city = other[i];
            while (position[city.index] != -1) {
                city = other[position[city.index]];
            }
            child.setCity(i, city);
        }
        return child;
    }

    /** Picks two different random tours and returns the better one. */
    private TSP.Tour tournamentSelection() {
        int first = RandomUtils.nextInt(population.size());
        int second = RandomUtils.nextInt(population.size());
        while (second == first) {
            second = RandomUtils.nextInt(population.size());
        }

        TSP.Tour tour1 = population.get(first);
        TSP.Tour tour2 = population.get(second);
        return tour1.getDistance() <= tour2.getDistance() ? tour1 : tour2;
    }
}
