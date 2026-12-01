package org.cis1200.airways;

import java.awt.*;

import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

public class GamePanel extends JPanel {

    // collections to represent game state
    private List<Airport> airports = new ArrayList<>();
    private List<Airplane> airplanes = new ArrayList<>();
    private List<Route> routes = new ArrayList<>();

    private boolean playing = false;
    private final JLabel status;

    public static final int COURT_WIDTH = 2000;
    public static final int COURT_HEIGHT = 1500;

    public static final int INTERVAL = 35;

    public GamePanel(JLabel status) {
        setBorder(BorderFactory.createLineBorder(Color.BLACK));
        
        Timer timer = new Timer(INTERVAL, e -> tick());
        timer.start();
        
        setFocusable(true);

        this.status = status;
        // TODO: run a visual test by making some objects here and drawing them
    }

    public void setupDemoGame() {
        airports.clear();
        airplanes.clear();
        routes.clear();

        airports.addAll(List.of(
            new Airport(500, 100),
            new Airport(1500, 1200)
        ));

        routes.add(
            new Route(airports)
        );

        airplanes.addAll(List.of(
            new Airplane(routes.get(0), 10)
        ));

        playing = true;
        status.setText("Running...");

        requestFocusInWindow();
    }

    private void tick() {
        if (playing) {
            for (Airplane airplane : airplanes) {
                airplane.advance(1);
            }

            repaint();
        }
    }

    @Override 
    public void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2d = (Graphics2D) g.create();
        try {
            
            // Draw routes, then airports, then airplanes, to
            // ensure objects don't overlap in unintended ways
            for (Drawable route : routes) {
                route.draw(g2d);
            }

            for (Drawable airport : airports) {
                airport.draw(g2d);
            }

            for (Drawable airplane : airplanes) {
                airplane.draw(g2d);
            }
        } finally {
            g2d.dispose();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(COURT_WIDTH, COURT_HEIGHT);
    }
}
