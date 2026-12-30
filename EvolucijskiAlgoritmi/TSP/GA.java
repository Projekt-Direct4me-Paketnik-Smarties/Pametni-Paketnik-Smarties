package algorithms;

import Utility.RandomUtils;
import problems.TSP;

import java.util.ArrayList;
import java.util.List;

public class GA {

    int popSize;
    double cr; //crossover probability
    double pm; //mutation probability

    ArrayList<TSP.Tour> population;
    ArrayList<TSP.Tour> offspring;
    int localSearchEvaluationLimit;

    public GA(int popSize, double cr, double pm) {
        this.popSize = popSize;
        this.cr = cr;
        this.pm = pm;
    }

    public TSP.Tour execute(TSP problem) {
        population = new ArrayList<>();
        offspring = new ArrayList<>();
        TSP.Tour best = null;

        for (int i = 0; i < popSize && problem.getNumberOfEvaluations() < problem.getMaxEvaluations(); i++) {
            TSP.Tour newTour = i == 0 ? problem.generateNearestNeighborTour() : problem.generateTour();
            problem.evaluate(newTour);
            population.add(newTour);
            if (best == null || newTour.getDistance() < best.getDistance()) {
                best = newTour.clone();
            }
        }

        localSearchEvaluationLimit = Math.min(problem.getMaxEvaluations(),
                Math.max(problem.getNumberOfEvaluations(), problem.getMaxEvaluations() / 10));
        TSP.Tour locallyImproved = improveWithTwoOpt(problem, best);
        if (locallyImproved.getDistance() < best.getDistance()) {
            best = locallyImproved;
        }

        while (problem.getNumberOfEvaluations() < problem.getMaxEvaluations()) {
            if (population.size() < 2) {
                break;
            }
            offspring.add(best.clone());
            while (offspring.size() < popSize) {
                TSP.Tour parent1 = tournamentSelection(null);
                TSP.Tour parent2 = tournamentSelection(parent1);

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

            for (int index = 1; index < offspring.size(); index++) {
                TSP.Tour off = offspring.get(index);
                if (RandomUtils.nextDouble() < pm) {
                    swapMutation(off);
                }
            }

            for (int index = 1; index < offspring.size(); index++) {
                if (problem.getNumberOfEvaluations() >= problem.getMaxEvaluations()) {
                    break;
                }
                TSP.Tour off = offspring.get(index);
                problem.evaluate(off);
                if (off.getDistance() < best.getDistance()) {
                    TSP.Tour improved = improveWithTwoOpt(problem, off);
                    best = improved.getDistance() < best.getDistance() ? improved.clone() : off.clone();
                }
            }

            population = new ArrayList<>(offspring);
            offspring.clear();
        }
        return best;
    }

    private TSP.Tour improveWithTwoOpt(TSP problem, TSP.Tour original) {
        if (original == null || original.getPath().length < 4) {
            return original == null ? null : original.clone();
        }

        TSP.Tour tour = original.clone();
        double tourDistance = tour.getDistance();

        int length = tour.getPath().length;
        int maxPasses = 3;
        for (int pass = 0; pass < maxPasses; pass++) {
            boolean improved = false;
            for (int left = 0; left < length - 2 && !improved; left++) {
                for (int right = left + 2; right < length; right++) {
                    if (problem.getNumberOfEvaluations() >= localSearchEvaluationLimit
                            || problem.getNumberOfEvaluations() >= problem.getMaxEvaluations()) {
                        return tour;
                    }
                    TSP.City[] reversed = tour.getPath().clone();
                    for (int index = left; index <= (left + right) / 2; index++) {
                        TSP.City city = reversed[index];
                        reversed[index] = reversed[left + right - index];
                        reversed[left + right - index] = city;
                    }

                    TSP.Tour candidate = tour.clone();
                    candidate.setPath(reversed);
                    problem.evaluate(candidate);
                    if (candidate.getDistance() + 1e-9 < tourDistance) {
                        tour = candidate;
                        tourDistance = candidate.getDistance();
                        improved = true;
                        break;
                    }
                }
            }
            if (!improved) {
                break;
            }
        }
        return tour;
    }

    private void swapMutation(TSP.Tour off) {
        int length = off.getPath().length;
        if (length < 2) {
            return;
        }
        int first = RandomUtils.nextInt(length);
        int second = RandomUtils.nextInt(length - 1);
        if (second >= first) {
            second++;
        }

        TSP.City firstCity = off.getPath()[first];
        off.setCity(first, off.getPath()[second]);
        off.setCity(second, firstCity);
    }

    private TSP.Tour[] pmx(TSP.Tour parent1, TSP.Tour parent2) {
        TSP.City[] firstParent = parent1.getPath();
        TSP.City[] secondParent = parent2.getPath();
        int length = firstParent.length;
        if (length < 2) {
            return new TSP.Tour[]{parent1.clone(), parent2.clone()};
        }
        int firstCut = RandomUtils.nextInt(length);
        int secondCut = RandomUtils.nextInt(length - 1);
        if (secondCut >= firstCut) {
            secondCut++;
        }
        int left = Math.min(firstCut, secondCut);
        int right = Math.max(firstCut, secondCut);

        TSP.City[] firstChild = createPmxChild(firstParent, secondParent, left, right);
        TSP.City[] secondChild = createPmxChild(secondParent, firstParent, left, right);
        TSP.Tour child1 = parent1.clone();
        TSP.Tour child2 = parent2.clone();
        child1.setPath(firstChild);
        child1.setDistance(Double.MAX_VALUE);
        child2.setPath(secondChild);
        child2.setDistance(Double.MAX_VALUE);
        return new TSP.Tour[]{child1, child2};
    }

    private TSP.Tour tournamentSelection(TSP.Tour excluded) {
        List<TSP.Tour> candidates = new ArrayList<>();
        for (TSP.Tour tour : population) {
            if (tour != excluded) {
                candidates.add(tour);
            }
        }
        int first = RandomUtils.nextInt(candidates.size());
        if (candidates.size() == 1) {
            return candidates.get(first);
        }
        int second = RandomUtils.nextInt(candidates.size() - 1);
        if (second >= first) {
            second++;
        }
        TSP.Tour candidate1 = candidates.get(first);
        TSP.Tour candidate2 = candidates.get(second);
        return candidate1.getDistance() <= candidate2.getDistance() ? candidate1 : candidate2;
    }

    private TSP.City[] createPmxChild(TSP.City[] segmentParent, TSP.City[] fillParent,
                                      int left, int right) {
        TSP.City[] child = new TSP.City[segmentParent.length];
        for (int index = left; index <= right; index++) {
            child[index] = segmentParent[index];
        }

        for (int index = left; index <= right; index++) {
            TSP.City city = fillParent[index];
            int positionInSegment = indexOf(segmentParent, city);
            if (positionInSegment >= left && positionInSegment <= right) {
                continue;
            }
            int position = index;
            while (child[position] != null) {
                position = indexOf(fillParent, segmentParent[position]);
            }
            child[position] = city;
        }

        for (int index = 0; index < child.length; index++) {
            if (child[index] == null) {
                child[index] = fillParent[index];
            }
        }
        return child;
    }

    private int indexOf(TSP.City[] cities, TSP.City city) {
        for (int index = 0; index < cities.length; index++) {
            if (cities[index] == city) {
                return index;
            }
        }
        return -1;
    }
}
