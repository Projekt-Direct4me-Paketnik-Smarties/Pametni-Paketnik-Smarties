package ui;

import algorithms.GA;
import problems.Locker;
import problems.TSP;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.util.List;

/**
 * Task 4.2: draws the cities of a .tsp file and redraws the tour every time the GA finds a better one.
 * It reads the .tsp file directly and does not write any files. Argument (optional): .tsp file to open.
 */
public class TourVisualizer {

    static final String[] FILES = {"bays29.tsp", "eil101.tsp", "a280.tsp", "pr1002.tsp", "dca1389.tsp",
            "direct4me_razdalja.tsp", "direct4me_cas.tsp"};

    JFrame frame = new JFrame("TSP - sprotni izris poti");
    TourPanel panel = new TourPanel();
    JLabel status = new JLabel(" ");

    JComboBox<String> files = new JComboBox<>(FILES);
    JButton open = new JButton("Odpri .tsp...");
    JSpinner popSize = new JSpinner(new SpinnerNumberModel(100, 3, 10000, 10));
    JSpinner cr = new JSpinner(new SpinnerNumberModel(0.8, 0.0, 1.0, 0.05));
    JSpinner pm = new JSpinner(new SpinnerNumberModel(0.1, 0.0, 1.0, 0.05));
    JSpinner evaluationsPerCity = new JSpinner(new SpinnerNumberModel(1000, 1, 1000000, 1000));
    JSpinner delay = new JSpinner(new SpinnerNumberModel(20, 0, 1000, 5));
    JButton start = new JButton("Zaženi");

    GA ga; // null when the algorithm is not running

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TourVisualizer(args.length > 0 ? args[0] : FILES[0]));
    }

    TourVisualizer(String firstFile) {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(files);
        controls.add(open);
        addField(controls, "Populacija", popSize);
        addField(controls, "Križanje", cr);
        addField(controls, "Mutacija", pm);
        addField(controls, "maxFes / mesto", evaluationsPerCity);
        addField(controls, "Zamik [ms]", delay);
        controls.add(start);

        frame.add(controls, BorderLayout.NORTH);
        frame.add(panel, BorderLayout.CENTER);
        frame.add(status, BorderLayout.SOUTH);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1150, 800);
        frame.setLocationRelativeTo(null);

        files.addActionListener(event -> showCities());
        open.addActionListener(event -> chooseFile());
        start.addActionListener(event -> {
            if (ga == null) {
                startAlgorithm();
            } else {
                ga.stop();
            }
        });

        frame.setVisible(true);
        select(firstFile);
    }

    static void addField(JPanel controls, String label, JSpinner spinner) {
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
        controls.add(new JLabel(label));
        controls.add(spinner);
    }

    void chooseFile() {
        JFileChooser chooser = new JFileChooser(".");
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            select(chooser.getSelectedFile().getPath());
        }
    }

    /** Selects the file in the list (adds it if needed); this also calls showCities(). */
    void select(String file) {
        if (((DefaultComboBoxModel<String>) files.getModel()).getIndexOf(file) == -1) {
            files.addItem(file);
        }
        files.setSelectedItem(file);
    }

    void showCities() {
        TSP problem = load();
        panel.show(problem, null);
        status.setText(problem == null ? " " : problem.getName() + ": " + problem.getCities().size() + " mest");
        start.setEnabled(problem != null);
    }

    /** Loads the selected file. Shows a message and returns null if it cannot be drawn. */
    TSP load() {
        String file = (String) files.getSelectedItem();
        try {
            TSP problem = new TSP(file, 0);
            if (problem.getName().startsWith("direct4me")) {
                setLockerCoordinates(problem);
            } else if (!problem.hasCoordinates()) {
                throw new IllegalArgumentException("Datoteka nima koordinat, zato je ni mogoče izrisati.");
            }
            return problem;
        } catch (IOException | RuntimeException e) {
            JOptionPane.showMessageDialog(frame, e.toString(), file, JOptionPane.ERROR_MESSAGE);
            return null;
        }
    }

    /** The direct4me matrices have no coordinates, so we take them from koordinate.csv. */
    static void setLockerCoordinates(TSP problem) throws IOException {
        List<Locker> lockers = Locker.loadAll();
        for (TSP.City city : problem.getCities()) {
            Locker locker = lockers.get(city.index);
            // one degree of longitude is shorter than one degree of latitude (about 0.69 times in Slovenia)
            city.x = locker.lon * Math.cos(Math.toRadians(46));
            city.y = locker.lat;
        }
    }

    void startAlgorithm() {
        TSP problem = load();
        if (problem == null) {
            return;
        }
        GA algorithm;
        try {
            long maxEvaluations = (long) (Integer) evaluationsPerCity.getValue() * problem.getCities().size();
            problem.setMaxEvaluations((int) Math.min(maxEvaluations, Integer.MAX_VALUE));
            algorithm = new GA((Integer) popSize.getValue(), (Double) cr.getValue(), (Double) pm.getValue());
        } catch (IllegalArgumentException e) {
            JOptionPane.showMessageDialog(frame, e.getMessage(), "Napaka", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int pause = (Integer) delay.getValue();
        algorithm.setBestListener((best, evaluations) -> {
            SwingUtilities.invokeLater(() -> showTour(problem, best, evaluations, "iskanje"));
            sleep(pause); // without a pause the changes would be too fast to see
        });
        ga = algorithm;
        setRunning(true);

        // the algorithm runs in its own thread, otherwise the window would freeze
        Thread thread = new Thread(() -> {
            TSP.Tour best = algorithm.execute(problem);
            SwingUtilities.invokeLater(() -> {
                showTour(problem, best, problem.getNumberOfEvaluations(), "končano");
                ga = null;
                setRunning(false);
            });
        });
        thread.setDaemon(true);
        thread.start();
    }

    static void sleep(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void setRunning(boolean running) {
        start.setText(running ? "Ustavi" : "Zaženi");
        files.setEnabled(!running);
        open.setEnabled(!running);
    }

    void showTour(TSP problem, TSP.Tour tour, int evaluations, String state) {
        panel.show(problem, tour);
        status.setText(problem.getName() + ": " + format(problem.getName(), tour.getDistance())
                + "   |   ovrednotenj: " + evaluations + " / " + problem.getMaxEvaluations() + "   |   " + state);
    }

    static String format(String name, double distance) {
        if (name.equals("direct4me_razdalja")) {
            return String.format("%.1f km", distance / 1000);
        }
        if (name.equals("direct4me_cas")) {
            long minutes = Math.round(distance / 60);
            return minutes / 60 + " h " + minutes % 60 + " min";
        }
        return String.format("%.0f", distance);
    }

    static class TourPanel extends JPanel {
        static final int MARGIN = 30;
        TSP problem;
        TSP.Tour tour;

        TourPanel() {
            setBackground(Color.WHITE);
        }

        void show(TSP problem, TSP.Tour tour) {
            this.problem = problem;
            this.tour = tour;
            repaint(); // Swing will call paintComponent
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (problem == null) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 1. find the area where the cities are
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (TSP.City city : problem.getCities()) {
                minX = Math.min(minX, city.x);
                maxX = Math.max(maxX, city.x);
                minY = Math.min(minY, city.y);
                maxY = Math.max(maxY, city.y);
            }

            // 2. calculate the position of every city on the screen
            double scale = Math.min((getWidth() - 2 * MARGIN) / (maxX - minX),
                    (getHeight() - 2 * MARGIN) / (maxY - minY));
            double left = (getWidth() - (maxX - minX) * scale) / 2; // centre the drawing
            double top = (getHeight() - (maxY - minY) * scale) / 2;
            int count = problem.getCities().size();
            double[] x = new double[count];
            double[] y = new double[count];
            for (TSP.City city : problem.getCities()) {
                x[city.index] = left + (city.x - minX) * scale;
                y[city.index] = top + (maxY - city.y) * scale; // on the screen y grows downwards
            }

            // 3. draw the tour: start -> all cities -> start
            if (tour != null) {
                Path2D line = new Path2D.Double();
                line.moveTo(x[0], y[0]);
                for (TSP.City city : tour.getPath()) {
                    line.lineTo(x[city.index], y[city.index]);
                }
                line.closePath();
                g.setColor(Color.BLACK);
                g.draw(line);
            }

            // 4. draw the cities; the starting city is blue
            double size = count > 500 ? 4 : 8;
            for (int i = 0; i < count; i++) {
                Ellipse2D circle = new Ellipse2D.Double(x[i] - size / 2, y[i] - size / 2, size, size);
                g.setColor(i == 0 ? Color.BLUE : Color.RED);
                g.fill(circle);
                g.setColor(Color.BLACK);
                g.draw(circle);
            }
        }
    }
}
