package ui;

import Utility.ProjectFiles;
import algorithms.GA;
import problems.TSP;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Naloga 4.2: sprotni izris poti. Neposredno odpre poljubno podprto datoteko .tsp, na njej zažene GA
 * in pot osveži ob vsakem izboljšanju. Ne potrebuje rezultatov drugih programov in ne piše datotek.
 * Neobvezen argument: pot do datoteke .tsp.
 */
public class TourVisualizer {

    private final JFrame frame = new JFrame("TSP - sprotni izris poti");
    private final TourPanel panel = new TourPanel();
    private final JLabel status = new JLabel(" ");

    private final JComboBox<File> files = new JComboBox<>();
    private final JButton open = new JButton("Odpri .tsp...");
    private final JButton run = new JButton("Zaženi");
    private final JSpinner population = new JSpinner(new SpinnerNumberModel(100, 3, 10_000, 10));
    private final JSpinner crossover = new JSpinner(new SpinnerNumberModel(0.8, 0.0, 1.0, 0.05));
    private final JSpinner mutation = new JSpinner(new SpinnerNumberModel(0.1, 0.0, 1.0, 0.05));
    private final JSpinner evaluations = new JSpinner(new SpinnerNumberModel(1000, 1, 1_000_000, 1000));
    private final JSpinner delay = new JSpinner(new SpinnerNumberModel(20, 0, 1000, 5));

    private final JCheckBox twoOpt = new JCheckBox("2-opt"); // neobvezno, glej GA.setTwoOpt

    private File currentFile;
    private GA algorithm; // null, kadar iskanje ne teče

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TourVisualizer(args.length > 0 ? new File(args[0]) : null));
    }

    private TourVisualizer(File initial) {
        File[] found = ProjectFiles.tspDirectory().toFile().listFiles((dir, name) -> name.endsWith(".tsp"));
        if (found != null) {
            Arrays.sort(found);
            for (File file : found) {
                files.addItem(file);
            }
        }
        files.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                                                                   int index, boolean selected, boolean focus) {
                String text = value == null ? "" : ((File) value).getName();
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(files);
        controls.add(open);
        addField(controls, "Populacija", population);
        addField(controls, "Križanje", crossover);
        addField(controls, "Mutacija", mutation);
        addField(controls, "maxFes / mesto", evaluations);
        addField(controls, "Zamik [ms]", delay);
        controls.add(twoOpt);
        controls.add(run);

        status.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        frame.add(controls, BorderLayout.NORTH);
        frame.add(panel, BorderLayout.CENTER);
        frame.add(status, BorderLayout.SOUTH);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1150, 800);
        frame.setLocationRelativeTo(null);

        files.addActionListener(event -> load((File) files.getSelectedItem()));
        open.addActionListener(event -> chooseFile());
        run.addActionListener(event -> {
            if (algorithm == null) {
                startSearch();
            } else {
                algorithm.stop();
            }
        });

        frame.setVisible(true);
        select(initial != null ? initial : (File) files.getSelectedItem());
    }

    private static void addField(JPanel controls, String label, JSpinner spinner) {
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
        controls.add(new JLabel(label));
        controls.add(spinner);
    }

    private void chooseFile() {
        JFileChooser chooser = new JFileChooser(ProjectFiles.tspDirectory().toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("TSPLIB (*.tsp)", "tsp"));
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            select(chooser.getSelectedFile());
        }
    }

    /** Izbere datoteko v seznamu (po potrebi jo doda); izbira sproži load(). */
    private void select(File file) {
        if (file == null) {
            return;
        }
        File absolute = file.getAbsoluteFile();
        if (((javax.swing.DefaultComboBoxModel<File>) files.getModel()).getIndexOf(absolute) < 0) {
            files.addItem(absolute);
        }
        files.setSelectedItem(absolute);
    }

    /** Prebere datoteko in takoj izriše mesta. */
    private void load(File file) {
        if (file == null) {
            return;
        }
        try {
            TSP problem = readProblem(file);
            currentFile = file;
            panel.show(problem, null);
            status.setText(problem.getName() + ": " + problem.getNumberOfCities() + " mest");
            run.setEnabled(true);
        } catch (IOException | RuntimeException exception) {
            currentFile = null;
            panel.show(null, null);
            status.setText(" ");
            run.setEnabled(false);
            JOptionPane.showMessageDialog(frame, exception.getMessage(), file.getName(), JOptionPane.ERROR_MESSAGE);
        }
    }

    static TSP readProblem(File file) throws IOException {
        TSP problem = new TSP(file.getPath(), 0);
        if (!problem.hasCoordinates()) {
            // matriki direct4me vsebujeta samo uteži; položaji paketnikov so v obstoječi koordinate.csv
            if (problem.getName() == null || !problem.getName().startsWith("direct4me")) {
                throw new IOException("Datoteka nima koordinat (NODE_COORD_SECTION ali DISPLAY_DATA_SECTION).");
            }
            List<ProjectFiles.Locker> lockers = ProjectFiles.lockers();
            double scale = Math.cos(Math.toRadians(lockers.get(0).lat)); // stopinja dolžine je krajša od stopinje širine
            List<double[]> coordinates = new ArrayList<>();
            for (ProjectFiles.Locker locker : lockers) {
                coordinates.add(new double[]{locker.lon * scale, locker.lat});
            }
            problem.setCoordinates(coordinates);
        }
        return problem;
    }

    private void startSearch() {
        TSP problem;
        GA ga;
        try {
            problem = readProblem(currentFile);
            long maxEvaluations = (long) (Integer) evaluations.getValue() * problem.getNumberOfCities();
            problem.setMaxEvaluations((int) Math.min(maxEvaluations, Integer.MAX_VALUE));
            ga = new GA((Integer) population.getValue(), (Double) crossover.getValue(), (Double) mutation.getValue());
            ga.setTwoOpt(twoOpt.isSelected());
        } catch (IOException | RuntimeException exception) {
            JOptionPane.showMessageDialog(frame, exception.getMessage(), "Napaka", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int pause = (Integer) delay.getValue();
        ga.setBestListener((best, count) -> {
            SwingUtilities.invokeLater(() -> showTour(problem, best, count, "iskanje"));
            if (pause > 0) {
                try {
                    Thread.sleep(pause); // brez zamika bi bile izboljšave prehitre za oko
                } catch (InterruptedException exception) {
                    ga.stop();
                }
            }
        });
        algorithm = ga;
        setRunning(true);

        Thread worker = new Thread(() -> {
            TSP.Tour best = ga.execute(problem);
            SwingUtilities.invokeLater(() -> {
                showTour(problem, best, problem.getNumberOfEvaluations(), "končano");
                algorithm = null;
                setRunning(false);
            });
        }, "GA");
        worker.setDaemon(true);
        worker.start();
    }

    private void setRunning(boolean running) {
        run.setText(running ? "Ustavi" : "Zaženi");
        files.setEnabled(!running);
        open.setEnabled(!running);
    }

    private void showTour(TSP problem, TSP.Tour tour, int count, String state) {
        panel.show(problem, tour);
        status.setText(String.format("%s: %s   |   ovrednotenj: %,d / %,d   |   %s", problem.getName(),
                format(problem, tour.getDistance()), count, problem.getMaxEvaluations(), state));
    }

    private static String format(TSP problem, double distance) {
        if ("direct4me_cas".equals(problem.getName())) {
            long minutes = Math.round(distance / 60);
            return String.format("%d h %02d min", minutes / 60, minutes % 60);
        }
        if ("direct4me_razdalja".equals(problem.getName())) {
            return String.format("%.1f km", distance / 1000);
        }
        return String.format("%.0f", distance);
    }

    static class TourPanel extends JPanel {
        private static final int MARGIN = 30;
        private TSP problem;
        private TSP.Tour tour;

        TourPanel() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(900, 650));
        }

        void show(TSP problem, TSP.Tour tour) {
            this.problem = problem;
            this.tour = tour;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (problem == null) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            List<TSP.City> cities = problem.getCities();
            double minX = cities.stream().mapToDouble(c -> c.x).min().orElse(0);
            double maxX = cities.stream().mapToDouble(c -> c.x).max().orElse(0);
            double minY = cities.stream().mapToDouble(c -> c.y).min().orElse(0);
            double maxY = cities.stream().mapToDouble(c -> c.y).max().orElse(0);
            double scale = Math.min((getWidth() - 2.0 * MARGIN) / Math.max(maxX - minX, 1e-9),
                    (getHeight() - 2.0 * MARGIN) / Math.max(maxY - minY, 1e-9));
            double left = (getWidth() - (maxX - minX) * scale) / 2;
            double top = (getHeight() - (maxY - minY) * scale) / 2;

            double[] x = new double[cities.size()];
            double[] y = new double[cities.size()];
            for (TSP.City city : cities) {
                x[city.index] = left + (city.x - minX) * scale;
                y[city.index] = top + (maxY - city.y) * scale; // y narašča navzgor (sever je zgoraj)
            }

            if (tour != null) {
                Path2D line = new Path2D.Double();
                int start = problem.getStart().index;
                line.moveTo(x[start], y[start]);
                for (TSP.City city : tour.getPath()) {
                    line.lineTo(x[city.index], y[city.index]);
                }
                line.closePath();
                g.setColor(Color.BLACK);
                g.setStroke(new BasicStroke(1.2f));
                g.draw(line);
            }

            double size = cities.size() > 500 ? 4 : 8;
            g.setStroke(new BasicStroke(1f));
            for (TSP.City city : cities) {
                Ellipse2D dot = new Ellipse2D.Double(x[city.index] - size / 2, y[city.index] - size / 2, size, size);
                g.setColor(city == problem.getStart() ? Color.BLUE : new Color(200, 0, 0));
                g.fill(dot);
                g.setColor(Color.BLACK);
                g.draw(dot);
            }
            g.dispose();
        }
    }
}
