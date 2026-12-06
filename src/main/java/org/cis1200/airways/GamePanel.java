package org.cis1200.airways;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.event.MouseAdapter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

public class GamePanel extends JPanel {

    // collections to represent game state
    private List<Airport> airports = new ArrayList<>();
    private List<Airplane> airplanes = new ArrayList<>();
    private List<Route> routes = new ArrayList<>();

    private static final List<Color> ROUTE_COLORS = List.of(
        Color.YELLOW,
        Color.RED,
        Color.BLUE,
        Color.CYAN,
        Color.GREEN,
        Color.ORANGE
    );

    private static int currentColor = 0;

    private Airport pressed;

    private static final double CLICK_TOLERANCE = 5;
    private Route pressedRoute;
    private Point2D clickStart;
    private Point2D clickEnd;

    private Route selectedRoute;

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

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override 
            public void mousePressed(MouseEvent m) {
                int x = m.getX();
                int y = m.getY();
                pressedRoute = null;

                // for making new route
                for (Airport airport : airports) {
                    if (airport.contains(x, y)) {
                        pressed = airport;
                        clickEnd = new Point2D.Double(x, y);
                        return;
                    }
                }

                // for extending current route

                // for selecting route
                for (Route route : routes) {
                    if (route.contains(x, y)) {
                        pressedRoute = route;
                        clickStart = new Point2D.Double(x, y);
                        break;
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent m) {
                if (pressed != null) {
                    clickEnd.setLocation(m.getX(), m.getY());
                    repaint();
                } else if (pressedRoute != null && clickStart.distance(m.getPoint()) > CLICK_TOLERANCE) {
                    pressedRoute = null;
                }
            }

            @Override 
            public void mouseReleased(MouseEvent m) {
                int x = m.getX();
                int y = m.getY();
                if (pressed != null) {
                    for (Airport airport : airports) {
                        if (airport.contains(x, y)) {
                            if (pressed != airport) {
                                routes.add(createRoute(List.of(pressed, airport)));
                            }
                            break;
                        }
                    }
                    pressed = null;
                } else if (pressedRoute != null && clickStart.distance(x, y) <= CLICK_TOLERANCE) {
                    selectedRoute = (selectedRoute != pressedRoute) ? pressedRoute : null;
                }
                pressedRoute = null;
                repaint();
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);

        this.status = status;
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
            createRoute(List.of(airport[0], airport[1], airport[4])),
            createRoute(List.of(airport[6], airport[2], airport[3])),
            createRoute(List.of(airport[4], airport[5], airport[6]))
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

    private Route createRoute(List<Airport> stops) {
        Color color = ROUTE_COLORS.get(currentColor);
        Route route = new Route(stops, color);
        currentColor = (currentColor + 1) % ROUTE_COLORS.size();
        return route;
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

            if (selectedRoute != null) selectedRoute.drawSelected(g2d);
            
            if (pressed != null) {
                Color oldColor = g2d.getColor();
                g2d.setColor(ROUTE_COLORS.get(currentColor));
                (new Leg(pressed.center(), clickEnd)).draw(g2d);
                g2d.setColor(oldColor);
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
