package problems;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import Utility.RandomUtils;

public class TSP {

    enum DistanceType {EUCLIDEAN, WEIGHTED}

    public class City {
        public int index;
        public double x, y;
    }

    public class Tour {

        double distance;
        int dimension;
        City[] path;

        public Tour(Tour tour) {
            distance = tour.distance;
            dimension = tour.dimension;
            path = tour.path.clone();
        }

        public Tour(int dimension) {
            this.dimension = dimension;
            path = new City[dimension];
            distance = Double.MAX_VALUE;
        }

        public Tour clone() {
            return new Tour(this);
        }

        public double getDistance() {
            return distance;
        }

        public void setDistance(double distance) {
            this.distance = distance;
        }

        public City[] getPath() {
            return path;
        }

        public void setPath(City[] path) {
            this.path = path.clone();
        }

        public void setCity(int index, City city) {
            path[index] = city;
            distance = Double.MAX_VALUE;
        }
    }

    String name;
    City start;
    List<City> cities = new ArrayList<>();
    int numberOfCities;
    double[][] weights;
    DistanceType distanceType = DistanceType.EUCLIDEAN;
    int numberOfEvaluations, maxEvaluations;


    public TSP(String path, int maxEvaluations) {
        loadData(path);
        numberOfEvaluations = 0;
        this.maxEvaluations = maxEvaluations;
    }

    public void evaluate(Tour tour) {
        if (tour == null || tour.getPath().length != numberOfCities - 1) {
            throw new IllegalArgumentException("A tour must contain every city except the starting city.");
        }

        double distance = calculateDistance(start, tour.getPath()[0]);
        for (int index = 0; index < tour.getPath().length - 1; index++) {
            distance += calculateDistance(tour.getPath()[index], tour.getPath()[index + 1]);
        }
        distance += calculateDistance(tour.getPath()[tour.getPath().length - 1], start);
        tour.setDistance(distance);
        numberOfEvaluations++;
    }

    private double calculateDistance(City from, City to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Cannot calculate a distance for a missing city.");
        }

        switch (distanceType) {
            case EUCLIDEAN:
                return Math.round(Math.hypot(from.x - to.x, from.y - to.y));
            case WEIGHTED:
                return weights[from.index][to.index];
            default:
                return Double.MAX_VALUE;
        }
    }

    public Tour generateTour() {
        List<City> path = new ArrayList<>(cities.subList(1, cities.size()));
        for (int index = path.size() - 1; index > 0; index--) {
            Collections.swap(path, index, RandomUtils.nextInt(index + 1));
        }

        Tour tour = new Tour(path.size());
        for (int index = 0; index < path.size(); index++) {
            tour.setCity(index, path.get(index));
        }
        return tour;
    }

    private void loadData(String path) {
        InputStream inputStream = TSP.class.getClassLoader().getResourceAsStream(path);
        if(inputStream == null) {
            System.err.println("File "+path+" not found!");
            return;
        }

        String edgeWeightType = "";
        String edgeWeightFormat = "";
        int dimension = 0;
        List<City> coordinateCities = new ArrayList<>();
        List<Double> edgeWeights = new ArrayList<>();
        String section = "";

        try (BufferedReader br = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.equalsIgnoreCase("EOF")) {
                    continue;
                }
                if (line.endsWith("_SECTION")) {
                    section = line;
                    continue;
                }
                if (section.equals("NODE_COORD_SECTION")) {
                    String[] values = line.split("\\s+");
                    City city = new City();
                    city.index = coordinateCities.size();
                    city.x = Double.parseDouble(values[1]);
                    city.y = Double.parseDouble(values[2]);
                    coordinateCities.add(city);
                } else if (section.equals("EDGE_WEIGHT_SECTION")) {
                    for (String value : line.split("\\s+")) {
                        edgeWeights.add(Double.parseDouble(value));
                    }
                } else if (section.isEmpty()) {
                    String[] header = line.replace(":", " ").trim().split("\\s+", 2);
                    if (header.length == 2) {
                        if (header[0].equals("NAME")) {
                            name = header[1];
                        } else if (header[0].equals("DIMENSION")) {
                            dimension = Integer.parseInt(header[1]);
                        } else if (header[0].equals("EDGE_WEIGHT_TYPE")) {
                            edgeWeightType = header[1];
                        } else if (header[0].equals("EDGE_WEIGHT_FORMAT")) {
                            edgeWeightFormat = header[1];
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        numberOfCities = dimension;
        if (edgeWeightType.equals("EUC_2D")) {
            distanceType = DistanceType.EUCLIDEAN;
            cities.addAll(coordinateCities);
        } else if (edgeWeightType.equals("EXPLICIT") && edgeWeightFormat.equals("FULL_MATRIX")) {
            distanceType = DistanceType.WEIGHTED;
            weights = new double[numberOfCities][numberOfCities];
            for (int from = 0; from < numberOfCities; from++) {
                City city = new City();
                city.index = from;
                cities.add(city);
                for (int to = 0; to < numberOfCities; to++) {
                    weights[from][to] = edgeWeights.get(from * numberOfCities + to);
                }
            }
        }

        start = cities.get(0);
    }

    public int getMaxEvaluations() {
        return maxEvaluations;
    }

    public int getNumberOfEvaluations() {
        return numberOfEvaluations;
    }
}
