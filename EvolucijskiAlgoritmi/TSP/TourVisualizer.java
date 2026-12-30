package ui;

import problems.TSP;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class TourVisualizer {

    private static int windowOffset;
    private final JFrame frame;
    private final TourPanel panel;

    private TourVisualizer() {
        this("TSP - izris poti");
    }

    private TourVisualizer(String title) {
        frame = new JFrame(title);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(new BorderLayout());

        panel = new TourPanel();
        frame.add(panel, BorderLayout.CENTER);
        frame.setMinimumSize(new Dimension(500, 400));
        frame.setSize(900, 700);
        frame.setLocationByPlatform(true);
    }

    public static TourVisualizer create() {
        return create("TSP - izris poti");
    }

    public static TourVisualizer create(String title) {
        final TourVisualizer[] visualizer = new TourVisualizer[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                visualizer[0] = new TourVisualizer(title);
                windowOffset += 40;
                visualizer[0].frame.setLocation(windowOffset % 400, windowOffset % 300);
                visualizer[0].frame.setVisible(true);
            });
        } catch (Exception exception) {
            throw new RuntimeException("Could not create the TSP visualization window.", exception);
        }
        return visualizer[0];
    }

    public void setProblem(TSP problem) {
        SwingUtilities.invokeLater(() -> panel.setProblem(problem));
    }

    public void setBestTour(TSP.Tour tour) {
        SwingUtilities.invokeLater(() -> panel.setBestTour(tour));
    }

    private static class TourPanel extends JPanel {
        private TSP problem;
        private TSP.Tour bestTour;

        TourPanel() {
            setBackground(Color.WHITE);
        }

        void setProblem(TSP problem) {
            this.problem = problem;
            bestTour = null;
            repaint();
        }

        void setBestTour(TSP.Tour tour) {
            bestTour = tour;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (problem == null) {
                drawText(g, "Nalaganje koncne poti...");
                g.dispose();
                return;
            }

            if (!problem.hasCoordinates()) {
                drawText(g, "Izbrani primer nima koordinat; izris poti ni mogoc.");
                g.dispose();
                return;
            }

            java.util.List<TSP.City> cities = problem.getCities();
            if (cities.isEmpty()) {
                drawText(g, "Ni podatkov o mestih.");
                g.dispose();
                return;
            }

            double minX = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            for (TSP.City city : cities) {
                minX = Math.min(minX, city.x);
                maxX = Math.max(maxX, city.x);
                minY = Math.min(minY, city.y);
                maxY = Math.max(maxY, city.y);
            }

            int width = getWidth();
            int height = getHeight();
            int margin = 55;
            int footerHeight = 45;
            double scaleX = maxX == minX ? 1 : (width - 2.0 * margin) / (maxX - minX);
            double scaleY = maxY == minY ? 1 : (height - margin - footerHeight - margin) / (maxY - minY);
            double scale = Math.min(scaleX, scaleY);

            double graphWidth = (maxX - minX) * scale;
            double graphHeight = (maxY - minY) * scale;
            double offsetX = margin + (width - 2.0 * margin - graphWidth) / 2.0;
            double offsetY = margin + (height - margin - footerHeight - margin - graphHeight) / 2.0;

            g.setColor(Color.DARK_GRAY);
            g.setStroke(new BasicStroke(1.5f));
            if (bestTour != null) {
                TSP.City previous = problem.getStart();
                for (TSP.City city : bestTour.getPath()) {
                    int x1 = toScreenX(previous, minX, offsetX, scale);
                    int y1 = toScreenY(previous, maxY, offsetY, scale);
                    int x2 = toScreenX(city, minX, offsetX, scale);
                    int y2 = toScreenY(city, maxY, offsetY, scale);
                    g.drawLine(x1, y1, x2, y2);
                    previous = city;
                }
                int lastX = toScreenX(previous, minX, offsetX, scale);
                int lastY = toScreenY(previous, maxY, offsetY, scale);
                int startX = toScreenX(problem.getStart(), minX, offsetX, scale);
                int startY = toScreenY(problem.getStart(), maxY, offsetY, scale);
                g.drawLine(lastX, lastY, startX, startY);
            }

            for (TSP.City city : cities) {
                int x = toScreenX(city, minX, offsetX, scale);
                int y = toScreenY(city, maxY, offsetY, scale);
                g.setColor(city == problem.getStart() ? Color.BLUE : Color.RED);
                g.fillOval(x - 5, y - 5, 10, 10);
                g.setColor(Color.BLACK);
                g.drawOval(x - 5, y - 5, 10, 10);
            }

            g.setColor(Color.BLACK);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 16));
            String title = problem.getName() == null ? "TSP" : problem.getName();
            String metric = problem.getName() != null && problem.getName().toLowerCase().contains("cas")
                    ? "Cas" : "Razdalja";
            String distance = bestTour == null ? "" : "   " + metric + ": " + bestTour.getDistance();
            g.drawString(title + distance, margin, height - 18);
            g.dispose();
        }

        private int toScreenX(TSP.City city, double minX, double offsetX, double scale) {
            return (int) Math.round(offsetX + (city.x - minX) * scale);
        }

        private int toScreenY(TSP.City city, double maxY, double offsetY, double scale) {
            return (int) Math.round(offsetY + (maxY - city.y) * scale);
        }

        private void drawText(Graphics2D g, String text) {
            g.setColor(Color.DARK_GRAY);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
            int textWidth = g.getFontMetrics().stringWidth(text);
            g.drawString(text, (getWidth() - textWidth) / 2, getHeight() / 2);
        }
    }
}
