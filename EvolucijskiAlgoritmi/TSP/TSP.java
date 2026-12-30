package problems;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
    boolean coordinatesAvailable;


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

    public Tour generateNearestNeighborTour() {
        City current = start;
        List<City> remaining = new ArrayList<>(cities.subList(1, cities.size()));
        Tour tour = new Tour(remaining.size());

        int position = 0;
        while (!remaining.isEmpty()) {
            City nearest = remaining.get(0);
            double nearestDistance = calculateDistance(current, nearest);
            for (int index = 1; index < remaining.size(); index++) {
                City candidate = remaining.get(index);
                double candidateDistance = calculateDistance(current, candidate);
                if (candidateDistance < nearestDistance) {
                    nearest = candidate;
                    nearestDistance = candidateDistance;
                }
            }
            tour.setCity(position++, nearest);
            remaining.remove(nearest);
            current = nearest;
        }
        return tour;
    }

    private void loadData(String path) {
        InputStream inputStream = null;
        Path[] candidates = {
                Paths.get(path),
                Paths.get("TSP", path),
                Paths.get("..", "TSP", path),
                Paths.get("EvolucijskiAlgoritmi", "TSP", path)
        };
        try {
            for (Path candidate : candidates) {
                if (Files.isRegularFile(candidate)) {
                    inputStream = Files.newInputStream(candidate);
                    break;
                }
            }
        } catch (IOException exception) {
            throw new RuntimeException("Cannot read TSP data file: " + path, exception);
        }
        if (inputStream == null) {
            inputStream = TSP.class.getClassLoader().getResourceAsStream(path);
        }
        if (inputStream == null) {
            throw new IllegalArgumentException("TSP data file not found: " + path);
        }

        String edgeWeightType = "";
        String edgeWeightFormat = "";
        int dimension = 0;
        List<City> coordinateCities = new ArrayList<>();
        List<double[]> displayCoordinates = new ArrayList<>();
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
                } else if (section.equals("DISPLAY_DATA_SECTION")) {
                    String[] values = line.split("\\s+");
                    displayCoordinates.add(new double[]{
                            Double.parseDouble(values[1]),
                            Double.parseDouble(values[2])
                    });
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
        if (dimension <= 0) {
            throw new IllegalArgumentException("TSP file has an invalid DIMENSION: " + path);
        }
        if (edgeWeightType.equals("EUC_2D")) {
            distanceType = DistanceType.EUCLIDEAN;
            cities.addAll(coordinateCities);
            coordinatesAvailable = !coordinateCities.isEmpty();
            if (coordinateCities.size() != numberOfCities) {
                throw new IllegalArgumentException("NODE_COORD_SECTION does not match DIMENSION in " + path);
            }
        } else if (edgeWeightType.equals("EXPLICIT") && edgeWeightFormat.equals("FULL_MATRIX")) {
            if (edgeWeights.size() != numberOfCities * numberOfCities) {
                throw new IllegalArgumentException("EDGE_WEIGHT_SECTION does not contain a full matrix in " + path);
            }
            distanceType = DistanceType.WEIGHTED;
            weights = new double[numberOfCities][numberOfCities];
            for (int from = 0; from < numberOfCities; from++) {
                City city = new City();
                city.index = from;
                if (from < displayCoordinates.size()) {
                    city.x = displayCoordinates.get(from)[0];
                    city.y = displayCoordinates.get(from)[1];
                }
                cities.add(city);
                for (int to = 0; to < numberOfCities; to++) {
                    weights[from][to] = edgeWeights.get(from * numberOfCities + to);
                }
            }
            coordinatesAvailable = displayCoordinates.size() == numberOfCities;
        } else {
            throw new IllegalArgumentException("Unsupported edge weight type/format in " + path
                    + ": " + edgeWeightType + "/" + edgeWeightFormat);
        }

        start = cities.get(0);
    }

    public int getMaxEvaluations() {
        return maxEvaluations;
    }

    public int getNumberOfEvaluations() {
        return numberOfEvaluations;
    }

    public String getName() {
        return name;
    }

    public City getStart() {
        return start;
    }

    public List<City> getCities() {
        return Collections.unmodifiableList(cities);
    }

    public boolean hasCoordinates() {
        return coordinatesAvailable;
    }

    public void loadDisplayCoordinates(Path coordinateFile) throws IOException {
        List<String> lines = Files.readAllLines(coordinateFile, StandardCharsets.UTF_8);
        if (lines.size() != numberOfCities + 1) {
            throw new IllegalArgumentException("Coordinate file must contain one row for every TSP city.");
        }

        double[] latitudes = new double[numberOfCities];
        double[] longitudes = new double[numberOfCities];
        double latitudeSum = 0;
        for (int index = 0; index < numberOfCities; index++) {
            String[] fields = lines.get(index + 1).split(",", 9);
            if (fields.length < 8 || Integer.parseInt(fields[0]) != index) {
                throw new IllegalArgumentException("Coordinate IDs must match the order of the TSP matrix.");
            }
            latitudes[index] = Double.parseDouble(fields[6]);
            longitudes[index] = Double.parseDouble(fields[7]);
            if (!Double.isFinite(latitudes[index]) || !Double.isFinite(longitudes[index])
                    || latitudes[index] < -90 || latitudes[index] > 90
                    || longitudes[index] < -180 || longitudes[index] > 180) {
                throw new IllegalArgumentException("Coordinate file contains invalid latitude or longitude.");
            }
            latitudeSum += latitudes[index];
        }

        double longitudeScale = Math.cos(Math.toRadians(latitudeSum / numberOfCities));
        for (int index = 0; index < numberOfCities; index++) {
            cities.get(index).x = longitudes[index] * longitudeScale;
            cities.get(index).y = latitudes[index];
        }
        coordinatesAvailable = true;
    }

    public Tour loadTour(Path tourFile) throws IOException {
        if (!Files.isRegularFile(tourFile)) {
            return null;
        }

        List<String> lines = Files.readAllLines(tourFile, StandardCharsets.UTF_8);
        if (lines.size() < 2) {
            return null;
        }

        double distance = Double.parseDouble(lines.get(0).trim());
        String[] indices = lines.get(1).trim().split("\\s+");
        Tour tour = new Tour(indices.length);
        for (int index = 0; index < indices.length; index++) {
            int cityIndex = Integer.parseInt(indices[index]);
            if (cityIndex == 0 || cityIndex < 0 || cityIndex >= cities.size()) {
                return null;
            }
            tour.setCity(index, cities.get(cityIndex));
        }
        tour.setDistance(distance);
        return tour;
    }
}
