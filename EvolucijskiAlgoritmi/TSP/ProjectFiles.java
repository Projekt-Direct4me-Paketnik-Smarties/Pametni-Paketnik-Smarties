package Utility;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Poti do datotek projekta, neodvisno od tega, iz katere mape je program zagnan. */
public class ProjectFiles {

    private ProjectFiles() {
    }

    /** Paketnik iz GeolocateScript/koordinate.csv; vrstni red je enak kot v matrikah. */
    public static class Locker {
        public final String city, address;
        public final double lat, lon;

        Locker(String city, String address, double lat, double lon) {
            this.city = city;
            this.address = address;
            this.lat = lat;
            this.lon = lon;
        }
    }

    /** Mapa TSP z datotekami .tsp. */
    public static Path tspDirectory() {
        for (Path dir = Paths.get("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            for (String candidate : new String[]{"", "TSP", "EvolucijskiAlgoritmi/TSP"}) {
                Path path = dir.resolve(candidate);
                if (Files.isRegularFile(path.resolve("TSPTest.java"))) {
                    return path;
                }
            }
        }
        throw new IllegalStateException("Mape TSP ni mogoče najti; program zaženite znotraj projekta.");
    }

    public static Path resultsDirectory() throws IOException {
        return Files.createDirectories(tspDirectory().resolve("results"));
    }

    public static List<Locker> lockers() throws IOException {
        Path file = tspDirectory().resolveSibling("GeolocateScript").resolve("koordinate.csv");
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        List<Locker> lockers = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            // id,mesto,naslov,opis,paketniki,posta,lat,lon,status,najdeno
            String[] fields = line.split(",", 9);
            lockers.add(new Locker(fields[1], fields[2],
                    Double.parseDouble(fields[6]), Double.parseDouble(fields[7])));
        }
        return lockers;
    }
}
