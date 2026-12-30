package com.lanteam.bookbox.utils.TSP.problems;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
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

        /** A tour that was changed after its last evaluation has no valid distance. */
        public boolean isEvaluated() {
            return distance != Double.MAX_VALUE;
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
    boolean coordinatesLoaded;


    public TSP(String path, int maxEvaluations) {
        loadData(path);
        numberOfEvaluations = 0;
        this.maxEvaluations = maxEvaluations;
    }

    /** Calculates the length of the whole tour: start -> path[0] -> ... -> path[last] -> start. */
    public void evaluate(Tour tour) {
        City[] path = tour.getPath();
        double distance = calculateDistance(start, path[0]);
        for (int index = 0; index < path.length; index++) {
            if (index + 1 < path.length)
                distance += calculateDistance(path[index], path[index + 1]);
            else
                distance += calculateDistance(path[index], start);
        }
        tour.setDistance(distance);
        numberOfEvaluations++;
    }

    private double calculateDistance(City from, City to) {
        switch (distanceType) {
            case EUCLIDEAN:
                double dx = from.x - to.x;
                double dy = from.y - to.y;
                // TSPLIB says that EUC_2D distances are rounded to the nearest integer
                return Math.rint(Math.sqrt(dx * dx + dy * dy));
            case WEIGHTED:
                return weights[from.index][to.index];
            default:
                return Double.MAX_VALUE;
        }
    }

    /** Creates a random tour. The starting city is not in the path, because it is always first and last. */
    public Tour generateTour() {
        Tour tour = new Tour(numberOfCities - 1);
        for (int i = 0; i < tour.path.length; i++) {
            tour.setCity(i, cities.get(i + 1));
        }

        // Fisher-Yates shuffle: every order of cities is equally likely
        for (int i = tour.path.length - 1; i > 0; i--) {
            int j = RandomUtils.nextInt(i + 1);
            City city = tour.path[i];
            tour.setCity(i, tour.path[j]);
            tour.setCity(j, city);
        }
        return tour;
    }

    private void loadData(String path) {
        // 1. read the whole file into a list of lines
        InputStream inputStream = open(path);

        List<String> lines = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(inputStream))) {
            String line = br.readLine();
            while (line != null) {
                lines.add(line.trim());
                line = br.readLine();
            }
        } catch (IOException e) {
            throw new RuntimeException("Cannot read " + path, e);
        }

        // 2. go through the lines; section remembers which block of data we are in
        String section = "";
        String edgeWeightType = "";
        String edgeWeightFormat = "";
        int coordinatesRead = 0;
        int weightsRead = 0;

        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }
            if (line.equals("EOF")) {
                break;
            }

            // keywords start with a letter, data lines start with a number
            if (Character.isLetter(line.charAt(0))) {
                String[] parts = line.split(":", 2);
                String keyword = parts[0].trim();
                String value = parts.length == 2 ? parts[1].trim() : "";

                switch (keyword) {
                    case "NAME":
                        name = value;
                        break;
                    case "DIMENSION":
                        numberOfCities = Integer.parseInt(value);
                        for (int i = 0; i < numberOfCities; i++) {
                            City city = new City();
                            city.index = i;
                            cities.add(city);
                        }
                        break;
                    case "EDGE_WEIGHT_TYPE":
                        edgeWeightType = value;
                        break;
                    case "EDGE_WEIGHT_FORMAT":
                        edgeWeightFormat = value;
                        break;
                    case "EDGE_WEIGHT_SECTION":
                        weights = new double[numberOfCities][numberOfCities];
                        section = keyword;
                        break;
                    case "NODE_COORD_SECTION":
                    case "DISPLAY_DATA_SECTION":
                        section = keyword;
                        break;
                    default:
                        break; // COMMENT, TYPE, ... are not needed
                }
                continue;
            }

            String[] values = line.split("\\s+");
            if (section.equals("EDGE_WEIGHT_SECTION")) {
                for (String value : values) {
                    weights[weightsRead / numberOfCities][weightsRead % numberOfCities] = Double.parseDouble(value);
                    weightsRead++;
                }
            } else {
                // "number x y"; numbers in the file start at 1, our indexes at 0
                City city = cities.get(Integer.parseInt(values[0]) - 1);
                city.x = Double.parseDouble(values[1]);
                city.y = Double.parseDouble(values[2]);
                coordinatesRead++;
            }
        }

        // 3. choose how distances will be calculated and check that all data was there
        if (edgeWeightType.equals("EUC_2D") && coordinatesRead == numberOfCities) {
            distanceType = DistanceType.EUCLIDEAN;
        } else if (edgeWeightType.equals("EXPLICIT") && edgeWeightFormat.equals("FULL_MATRIX")
                && weightsRead == numberOfCities * numberOfCities) {
            distanceType = DistanceType.WEIGHTED;
        } else {
            throw new IllegalArgumentException(path + " is incomplete or has an unsupported type: "
                    + edgeWeightType + " " + edgeWeightFormat);
        }

        coordinatesLoaded = coordinatesRead == numberOfCities;

        // 4. the starting city is always at index 0
        start = cities.get(0);
    }

    /** Opens a file from the Resources Root, or any other file if a full path is given. */
    private InputStream open(String path) {
        InputStream inputStream = TSP.class.getClassLoader().getResourceAsStream(path);
        if (inputStream == null) {
            try {
                inputStream = new FileInputStream(path);
            } catch (IOException e) {
                throw new IllegalArgumentException("File " + path + " not found!", e);
            }
        }
        return inputStream;
    }

    public String getName() {
        return name;
    }

    public List<City> getCities() {
        return cities;
    }

    /** Without coordinates the problem can be solved, but not drawn. */
    public boolean hasCoordinates() {
        return coordinatesLoaded;
    }

    public double[][] getWeights() {
        return weights;
    }

    public int getMaxEvaluations() {
        return maxEvaluations;
    }

    public void setMaxEvaluations(int maxEvaluations) {
        this.maxEvaluations = maxEvaluations;
    }

    public int getNumberOfEvaluations() {
        return numberOfEvaluations;
    }
}
