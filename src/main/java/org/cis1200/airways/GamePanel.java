package org.cis1200.airways;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.event.MouseAdapter;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.*;

import static org.cis1200.airways.Route.Endpoint.START;
import static org.cis1200.airways.Route.Endpoint.END;

public class GamePanel extends JPanel {
    private final GameState game;
    private Route.Endpoint draggedEndpoint = null;

    private static final List<Color> ROUTE_COLORS = List.of(
        Color.YELLOW,
        Color.RED,
        Color.BLUE,
        Color.CYAN,
        Color.GREEN,
        Color.ORANGE
    );

    private static int currentColor = 0;

    private Airport pressedAirport;

    // keep tolerance consistent in pixels even as scale changes
    private static final double CLICK_TOLERANCE_PX = 5;
    private Route pressedRoute;
    private Point2D clickStart;
    private Point2D clickEnd;

    private Route selectedRoute;
    private Airport pressedRemove = null;

    private boolean playing = false;
    private final JLabel status;

    public static final int DEFAULT_WIDTH = GameState.MAP_WIDTH;
    public static final int DEFAULT_HEIGHT = GameState.MAP_HEIGHT;

    public static final int INTERVAL = 20;

    private static final double NS_PER_S = 1e9;

    private final Timer timer;
    private long lastNanoTime;

    private final JLabel freePlanesLabel;
    private final JLabel passengersDeliveredLabel;
    private final IntConsumer onGameOver;

    public GamePanel(JLabel status, JLabel freePlanesLabel, JLabel passengersDeliveredLabel, IntConsumer loseCallback) {
        this(new GameState(), status, freePlanesLabel, passengersDeliveredLabel, loseCallback);
    }

    GamePanel(GameState game, JLabel status, JLabel freePlanesLabel, JLabel passengersDeliveredLabel,
            IntConsumer loseCallback) {
        this.game = game;
        setBorder(BorderFactory.createLineBorder(Color.BLACK));

        this.freePlanesLabel = freePlanesLabel;
        this.passengersDeliveredLabel = passengersDeliveredLabel;

        onGameOver = loseCallback;

        timer = new Timer(INTERVAL, e -> tick());

        setFocusable(true);

        this.lastNanoTime = System.nanoTime();

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override 
            public void mousePressed(MouseEvent m) {
                Point2D pixelPoint = m.getPoint();
                Point2D mapPoint = toMapPoint(pixelPoint);
                pressedRoute = null;

                if (selectedRoute != null) {
                    for (Airport stop : selectedRoute) {
                        if (stop.inRemove(mapPoint)) {
                            pressedRemove = stop;
                            clickStart = pixelPoint;
                            return;
                        }
                    }

                    for (Route.Endpoint endpoint : Route.Endpoint.values()) {
                        if (selectedRoute.getExtension(endpoint).contains(mapPoint)) {
                            draggedEndpoint = endpoint;
                            pressedAirport = endpoint == START ? selectedRoute.getFirst() : selectedRoute.getLast();
                            clickEnd = mapPoint;
                            repaint();
                            return;
                        }
                    }
                }

                // for making new route
                Airport airport = airportAt(mapPoint);
                if (airport != null) {
                    pressedAirport = airport;
                    clickEnd = mapPoint;
                    return;
                }

                // for extending current route

                // for selecting route
                clickStart = pixelPoint;
                for (Route route : game.routes()) {
                    if (route.contains(mapPoint)) {
                        pressedRoute = route;
                        return;
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent m) {
                Point2D pixelPoint = m.getPoint();
                Point2D mapPoint = toMapPoint(pixelPoint);
                if (pressedAirport != null) {
                    clickEnd.setLocation(mapPoint);
                    repaint();
                } else if (clickStart != null && clickStart.distance(pixelPoint) > CLICK_TOLERANCE_PX) {
                    pressedRoute = null;
                    clickStart = null;
                }
            }

            @Override 
            public void mouseReleased(MouseEvent m) {
                Point2D pixelPoint = m.getPoint();
                Point2D mapPoint = toMapPoint(pixelPoint);

                if (pressedRemove != null) {
                    if (clickStart != null
                        && clickStart.distance(pixelPoint) <= CLICK_TOLERANCE_PX
                        && pressedRemove.inRemove(mapPoint)
                    ) {
                        if (game.removeStop(selectedRoute, pressedRemove)) {
                            selectedRoute = null;
                        }
                    }
                    pressedRemove = null;
                    clickStart = null;
                    repaint();
                    return;
                }

                if (pressedAirport != null) {
                    Airport airport = airportAt(mapPoint);
                    if (airport != null) {
                        Route newRoute = applyRouteDrop(airport);
                        if (newRoute != null) {
                            selectedRoute = newRoute;
                        }
                    }
                    pressedAirport = null;
                } else if (clickStart != null && clickStart.distance(pixelPoint) <= CLICK_TOLERANCE_PX) {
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
    }

    void stopGame() {
        playing = false;
        timer.stop();
    }

    void startClock() {
        playing = true;
        lastNanoTime = System.nanoTime();
        timer.start();
    }

    public void startNewGame(MapDefinition map) {
        game.startNewGame(map);

        draggedEndpoint = null;
        pressedAirport = null;
        pressedRoute = null;
        clickStart = null;
        clickEnd = null;
        selectedRoute = null;
        pressedRemove = null;

        updateHud();
        startClock();
    }

    private void updateHud() {
        freePlanesLabel.setText("Free planes: " + game.getFreePlanes());
        passengersDeliveredLabel.setText("Passengers delivered: " + game.getCompletedJourneys());
    }

    Airport airportAt(Point2D point) {
        for (Airport airport : game.airports()) {
            if (airport.contains(point)) return airport;
        }
        return null;
    }

    private void tick() {
        long now = System.nanoTime();
        double elapsed = (now - lastNanoTime) / NS_PER_S;
        lastNanoTime = now;
        advanceGame(elapsed);
    }

    void advanceGame(double elapsed) {
        if (!playing) return;

        game.advance(elapsed);
        updateHud();
        if (game.isGameOver()) {
            stopGame();
            onGameOver.accept(game.getCompletedJourneys());
        }
        repaint();
    }

    private Route applyRouteDrop(Airport airport) {
        if (draggedEndpoint != null) {
            game.extendRoute(selectedRoute, draggedEndpoint, airport);
            return null;
        }
        if (pressedAirport.equals(airport)) return null;

        Route route = createRoute(List.of(pressedAirport, airport));
        game.addRoute(route);
        updateHud();
        return route;
    }

    public void assignPlaneToSelected() {
        game.assignPlane(selectedRoute);
        updateHud();
    }

    public void requestRecallFromSelected() {
        game.requestRecall(selectedRoute);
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
        double scale = mapRatio();

        Point2D offset = calcOffset(scale);

        g2d.translate(offset.getX(), offset.getY());
        g2d.scale(scale, scale);

        try {

            g2d.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            Graphics2D gt = (Graphics2D) g2d.create(); // for transparency of retiring routes
            try {
                gt.setComposite(AlphaComposite.SrcOver.derive(0.25f)); // sets to 25% opacity hopefully
                for (Route route : game.retiringRoutes()) {
                    route.draw(gt);
                }
            } finally {
                gt.dispose();
            }

            // Draw routes, then airports, then airplanes, to
            // ensure objects don't overlap in unintended ways
            for (Route route : game.routes()) {
                route.draw(g2d);
            }

            boolean creatingRoute = pressedAirport != null && draggedEndpoint == null;

            if (selectedRoute != null && !creatingRoute) {
                selectedRoute.drawSelected(g2d);
                
                if (draggedEndpoint != START) {
                    selectedRoute.drawExtension(g2d, START);
                }

                if (draggedEndpoint != END) {
                    selectedRoute.drawExtension(g2d, END);
                }
            }
            
            if (pressedAirport != null) {
                Leg preview = new Leg(pressedAirport.center(), clickEnd);
                g2d.setColor(Color.BLACK);
                preview.outline(g2d);
                g2d.setColor(draggedEndpoint == null
                    ? ROUTE_COLORS.get(currentColor)
                    : selectedRoute.getColor()
                );
                preview.draw(g2d);
            }
            
            for (Airport airport : game.airports()) {
                airport.draw(g2d);
            }
            
            for (Airplane airplane : game.airplanes()) {
                airplane.draw(g2d);
            }
            if (selectedRoute != null) {
                for (Airport stop : selectedRoute) {
                    stop.drawRemoveButton(g2d);
                }
            }
        } finally {
            g2d.dispose();
        }
    }

    private Point2D calcOffset(double scale) {
        double drawWidth = DEFAULT_WIDTH * scale;
        double drawHeight = DEFAULT_HEIGHT * scale;
        double offsetX = (getWidth() - drawWidth) / 2.0;
        double offsetY = (getHeight() - drawHeight) / 2.0;

        return new Point2D.Double(offsetX, offsetY);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }

    private double mapRatio() {
        return Math.min(
            getWidth() / (double) DEFAULT_WIDTH, 
            getHeight() / (double) DEFAULT_HEIGHT
        );
    }

    private Point2D toMapPoint(Point2D p) {
        double scale = mapRatio();
        Point2D offset = calcOffset(scale);
        return new Point2D.Double(
            (p.getX() - offset.getX()) / scale,
            (p.getY() - offset.getY()) / scale
        );
    }
}
