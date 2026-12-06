package org.cis1200.airways;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.event.MouseAdapter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.swing.*;

// just don't feel like typing these a billion times
import static org.cis1200.airways.Route.Endpoint.START;
import static org.cis1200.airways.Route.Endpoint.END;

public class GamePanel extends JPanel {
    private Route.Endpoint draggedEndpoint = null;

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

    private int freePlanes;

    private JLabel freePlanesLabel;
    private final JLabel passengersDeliveredLabel;

    public int completedJourneys;

    public GamePanel(JLabel status, JLabel freePlanesLabel, JLabel passengersDeliveredLabel) {
        setBorder(BorderFactory.createLineBorder(Color.BLACK));

        this.freePlanesLabel = freePlanesLabel;
        this.passengersDeliveredLabel = passengersDeliveredLabel;

        Timer timer = new Timer(INTERVAL, e -> tick());
        timer.start();

        setFocusable(true);

        this.lastNanoTime = System.nanoTime();

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override 
            public void mousePressed(MouseEvent m) {
                Point2D point = m.getPoint();
                pressedRoute = null;

                if (selectedRoute != null) {
                    for (Route.Endpoint endpoint : Route.Endpoint.values()) {
                        if (selectedRoute.getExtension(endpoint).contains(point)) {
                            draggedEndpoint = endpoint;
                            pressed = endpoint == START ? selectedRoute.getFirst() : selectedRoute.getLast();
                            clickEnd = point;
                            repaint();
                            return;
                        }
                    }
                }

                // for making new route
                for (Airport airport : airports) {
                    if (airport.contains(point)) {
                        pressed = airport;
                        clickEnd = point;
                        return;
                    }
                }

                // for extending current route

                // for selecting route
                clickStart = point;
                for (Route route : routes) {
                    if (route.contains(point)) {
                        pressedRoute = route;
                        return;
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent m) {
                Point2D point = m.getPoint();
                if (pressed != null) {
                    clickEnd.setLocation(point);
                    repaint();
                } else if (clickStart != null && clickStart.distance(point) > CLICK_TOLERANCE) {
                    pressedRoute = null;
                    clickStart = null;
                }
            }

            @Override 
            public void mouseReleased(MouseEvent m) {
                Point2D point = m.getPoint();

                if (pressed != null) {
                    for (Airport airport : airports) {
                        if (airport.contains(point)) {
                            Route newRoute = applyRouteDrop(airport);
                            if (newRoute != null) selectedRoute = newRoute;
                            break;
                        }
                    }
                    pressed = null;
                } else if (clickStart != null && clickStart.distance(point) <= CLICK_TOLERANCE) {
                    selectedRoute = (selectedRoute != pressedRoute) ? pressedRoute : null;
                }
                pressedRoute = null;
                draggedEndpoint = null;
                repaint();
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);

        this.status = status;
        this.completedJourneys = 0;
    }
    
    public void setupDemoGame() {
        setFreePlanes(2);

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

        airports.get(0).enqueuePassenger(new Passenger(airport[1]));

        playing = true;
        status.setText("Running...");

        requestFocusInWindow();
    }

    private void tick() {
        if (playing) {
            long now = System.nanoTime();
            double elapsed = (now - lastNanoTime) / NS_PER_S;
            lastNanoTime = now;

            // using explicit iterator bc for-each would throw ConcurrentModificationException
            // and regular for loop would have to account for changing final index
            Iterator<Airplane> airplanesIterator = airplanes.iterator();
            while (airplanesIterator.hasNext()) {
                Airplane airplane = airplanesIterator.next();
                if (airplane.recalled() && airplane.grounded()) {
                    airplanesIterator.remove();
                    setFreePlanes(freePlanes + 1);
                    continue;
                } else {
                    completedJourneys += airplane.advance(elapsed);
                    passengersDeliveredLabel.setText("Passengers delivered: " + completedJourneys);
                }
            }

            
            repaint();
        }
    }

    private Route applyRouteDrop(Airport airport) {
        Route newRoute = null;
        if (draggedEndpoint == null) {
            if (pressed.equals(airport)) return null;
            newRoute = createRoute(List.of(pressed, airport));
            routes.add(newRoute);
            assignPlane(newRoute);
            return newRoute;
        }
        
        Airport opposite = draggedEndpoint == START ? selectedRoute.getLast() : selectedRoute.getFirst();
        if (airport.equals(opposite)) {
            selectedRoute.closeLoop();
        } else if (!selectedRoute.contains(airport)) {
            if (draggedEndpoint == START) {
                selectedRoute.addFirst(airport);
            } else {
                selectedRoute.addLast(airport);
            }
        }
        return null;
    }

    private void assignPlane(Route route) {
        if (route == null || freePlanes <= 0) return;
        airplanes.add(new Airplane(route));
        setFreePlanes(freePlanes - 1);
    }

    public void assignPlaneToSelected() {
        assignPlane(selectedRoute);
    }

    // doesn't actually unassign, just marks for tick to remove it at next landing
    private void requestRecall(Route route) {
        if (route == null) return;
        for (Airplane airplane : airplanes) {
            if (airplane.onRoute(route) && !airplane.recalled()) {
                airplane.markForRemoval();
                break;
            }
        }
    }

    public void requestRecallFromSelected() {
        requestRecall(selectedRoute);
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

            g2d.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            // Draw routes, then airports, then airplanes, to
            // ensure objects don't overlap in unintended ways
            for (Drawable route : routes) {
                route.draw(g2d);
            }

            boolean creatingRoute = pressed != null && draggedEndpoint == null;

            if (selectedRoute != null && !creatingRoute) {
                selectedRoute.drawSelected(g2d);
                
                if (draggedEndpoint != START) {
                    selectedRoute.drawExtension(g2d, START);
                }

                if (draggedEndpoint != END) {
                    selectedRoute.drawExtension(g2d, END);
                }
            }
            
            if (pressed != null) {
                Leg preview = new Leg(pressed.center(), clickEnd);
                g2d.setColor(Color.BLACK);
                preview.outline(g2d);
                g2d.setColor(draggedEndpoint == null
                    ? ROUTE_COLORS.get(currentColor)
                    : selectedRoute.getColor()
                );
                preview.draw(g2d);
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

    public int getFreePlanes() {
        return freePlanes;
    }

    private void setFreePlanes(int count) {
        freePlanes = count;
        freePlanesLabel.setText("Free planes: " + freePlanes);
    }
}
