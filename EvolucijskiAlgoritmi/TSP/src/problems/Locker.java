package problems;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** One Direct4.me locker from koordinate.csv. The order is the same as in the direct4me matrices. */
public class Locker {

    public String city, address;
    public double lat, lon;

    public static List<Locker> loadAll() throws IOException {
        // the first path works if the program is started in the folder TSP, the second if in the repository root
        Path file = Paths.get("../GeolocateScript/koordinate.csv");
        if (!Files.exists(file)) {
            file = Paths.get("EvolucijskiAlgoritmi/GeolocateScript/koordinate.csv");
        }

        List<String> lines = Files.readAllLines(file);
        List<Locker> lockers = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) { // the first line is the header
            // id,mesto,naslov,opis,paketniki,posta,lat,lon,...
            String[] values = line.split(",");
            Locker locker = new Locker();
            locker.city = values[1];
            locker.address = values[2];
            locker.lat = Double.parseDouble(values[6]);
            locker.lon = Double.parseDouble(values[7]);
            lockers.add(locker);
        }
        return lockers;
    }
}
