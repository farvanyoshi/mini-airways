package org.cis1200.airways;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseAdapter;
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

    public static final int INTERVAL = 20;

    private static final double NS_PER_S = 1e9;

    private long lastNanoTime;

    public GamePanel(JLabel status) {
        setBorder(BorderFactory.createLineBorder(Color.BLACK));

        Timer timer = new Timer(INTERVAL, e -> tick());
        timer.start();

        setFocusable(true);

        this.lastNanoTime = System.nanoTime();

        addMouseListener(new MouseAdapter() {
            @Override 
            public void mousePressed(MouseEvent m) {
                int x = m.getX();
                int y = m.getY();

                // only implementing grabbing route endpoints for now
                // that means i still need to be able to detect airport hits
                
                
            }
        });

        this.status = status;
        // TODO: run a visual test by making some objects here and drawing them
    }

    public void setupDemoGame() {
        airports.clear();
        airplanes.clear();
        routes.clear();

        Airport[] airport = {
            new Airport(500, 100),
            new Airport(1500, 1200),
            new Airport(200, 800),
            new Airport(1492, 723),
            new Airport(878, 1182),
            new Airport(1828, 405),
            new Airport(840, 696)
        };

        airports.addAll(List.of(airport));

        routes.addAll(List.of(
            new Route(List.of(airport[0], airport[1], airport[4])),
            new Route(List.of(airport[6], airport[2], airport[3])),
            new Route(List.of(airport[4], airport[5], airport[6]))
        ));

        airplanes.addAll(List.of(
            new Airplane(routes.get(0), 200),
            new Airplane(routes.get(1), 100),
            new Airplane(routes.get(0), 50),
            new Airplane(routes.get(2), 400)
        ));

        playing = true;
        status.setText("Running...");

        requestFocusInWindow();
    }

    private void tick() {
        if (playing) {
            long now = System.nanoTime();
            double elapsed = (now - lastNanoTime) / NS_PER_S;
            lastNanoTime = now;
            for (Airplane airplane : airplanes) {
                airplane.advance(elapsed);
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
