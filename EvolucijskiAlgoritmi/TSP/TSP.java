package problems;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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

    /** Zaporedje vseh mest razen začetnega; pot se začne in konča v začetnem mestu. */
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

        /** Vsaka sprememba poti (setCity, setPath) razveljavi izračunano razdaljo. */
        public boolean isEvaluated() {
            return distance != Double.MAX_VALUE;
        }

        public City[] getPath() {
            return path;
        }

        public void setPath(City[] path) {
            this.path = path.clone();
            distance = Double.MAX_VALUE;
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

    /**
     * @param path ime vira na classpathu (Resources Root) ali pot do datoteke .tsp
     */
    public TSP(String path, int maxEvaluations) {
        loadData(path);
        numberOfEvaluations = 0;
        this.maxEvaluations = maxEvaluations;
    }

    public void evaluate(Tour tour) {
        City[] path = tour.getPath();
        double distance = calculateDistance(start, path[0]);
        for (int index = 0; index + 1 < path.length; index++) {
            distance += calculateDistance(path[index], path[index + 1]);
        }
        distance += calculateDistance(path[path.length - 1], start);
        tour.setDistance(distance);
        numberOfEvaluations++;
    }

    public double calculateDistance(City from, City to) {
        switch (distanceType) {
            case EUCLIDEAN:
                // TSPLIB (EUC_2D) predpisuje zaokrožitev na najbližje celo število
                double dx = from.x - to.x;
                double dy = from.y - to.y;
                return Math.rint(Math.sqrt(dx * dx + dy * dy));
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
        tour.setPath(path.toArray(new City[0]));
        return tour;
    }

    private void loadData(String path) {
        String type = "";
        String format = "";
        List<double[]> coordinates = new ArrayList<>();
        List<Double> edgeWeights = new ArrayList<>();

        String section = "";
        for (String rawLine : readLines(path)) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.equals("EOF")) {
                break;
            }
            // razdelek se začne z vrstico, ki se začne s črko (podatki so vedno številke)
            if (Character.isLetter(line.charAt(0))) {
                String[] parts = line.split(":", 2);
                String key = parts[0].trim();
                String value = parts.length > 1 ? parts[1].trim() : "";
                section = key.endsWith("_SECTION") ? key : "";
                switch (key) {
                    case "NAME":
                        name = value;
                        break;
                    case "DIMENSION":
                        numberOfCities = Integer.parseInt(value);
                        break;
                    case "EDGE_WEIGHT_TYPE":
                        type = value;
                        break;
                    case "EDGE_WEIGHT_FORMAT":
                        format = value;
                        break;
                    default:
                        break;
                }
                continue;
            }

            String[] values = line.split("\\s+");
            if (section.equals("NODE_COORD_SECTION") || section.equals("DISPLAY_DATA_SECTION")) {
                coordinates.add(new double[]{Double.parseDouble(values[1]), Double.parseDouble(values[2])});
            } else if (section.equals("EDGE_WEIGHT_SECTION")) {
                for (String value : values) {
                    edgeWeights.add(Double.parseDouble(value));
                }
            }
        }

        if (numberOfCities < 3) {
            throw new IllegalArgumentException(path + ": DIMENSION manjka ali je manjši od 3.");
        }
        for (int index = 0; index < numberOfCities; index++) {
            City city = new City();
            city.index = index;
            cities.add(city);
        }
        start = cities.get(0);

        if (!coordinates.isEmpty()) {
            setCoordinates(coordinates);
        }

        if (type.equals("EUC_2D")) {
            distanceType = DistanceType.EUCLIDEAN;
            if (!coordinatesAvailable) {
                throw new IllegalArgumentException(path + ": manjkajo koordinate mest.");
            }
        } else if (type.equals("EXPLICIT") && format.equals("FULL_MATRIX")) {
            distanceType = DistanceType.WEIGHTED;
            if (edgeWeights.size() != numberOfCities * numberOfCities) {
                throw new IllegalArgumentException(path + ": matrika nima DIMENSION x DIMENSION vrednosti.");
            }
            weights = new double[numberOfCities][numberOfCities];
            for (int index = 0; index < edgeWeights.size(); index++) {
                weights[index / numberOfCities][index % numberOfCities] = edgeWeights.get(index);
            }
        } else {
            throw new IllegalArgumentException(path + ": nepodprt tip povezav " + type + " " + format);
        }
    }

    private static List<String> readLines(String path) {
        List<String> lines = new ArrayList<>();
        try (InputStream input = open(path);
             BufferedReader br = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Datoteke ni mogoče prebrati: " + path, e);
        }
        return lines;
    }

    private static InputStream open(String path) throws IOException {
        File file = new File(path);
        if (file.isFile()) {
            return new FileInputStream(file);
        }
        InputStream resource = TSP.class.getClassLoader().getResourceAsStream(path);
        if (resource == null) {
            throw new IOException("Datoteka " + path + " ne obstaja.");
        }
        return resource;
    }

    /** Nastavi koordinate mest (samo za izris, če je problem podan z matriko uteži). */
    public void setCoordinates(List<double[]> coordinates) {
        if (coordinates.size() != numberOfCities) {
            throw new IllegalArgumentException("Število koordinat (" + coordinates.size()
                    + ") se ne ujema s številom mest (" + numberOfCities + ").");
        }
        for (int index = 0; index < numberOfCities; index++) {
            cities.get(index).x = coordinates.get(index)[0];
            cities.get(index).y = coordinates.get(index)[1];
        }
        coordinatesAvailable = true;
    }

    public boolean hasCoordinates() {
        return coordinatesAvailable;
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

    public int getNumberOfCities() {
        return numberOfCities;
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
}
