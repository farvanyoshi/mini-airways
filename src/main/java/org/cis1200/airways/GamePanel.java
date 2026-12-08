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
    private GameState game;
    private Route.Endpoint draggedEndpoint = null;

    private static final List<Color> ROUTE_COLORS =
            List.of(Color.YELLOW, Color.RED, Color.BLUE, Color.CYAN, Color.GREEN, Color.ORANGE);
    private static final int ROUTE_SWATCH_SIZE = 24;
    private static final int ROUTE_SWATCH_GAP = 8;

    private int currentColor;
    private final JComponent routeColorStrip = new JComponent() {
        @Override
        public Dimension getPreferredSize() {
            int width = ROUTE_COLORS.size() * (ROUTE_SWATCH_SIZE + ROUTE_SWATCH_GAP);
            return new Dimension(width, ROUTE_SWATCH_SIZE + ROUTE_SWATCH_GAP);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D swatches = (Graphics2D) g.create();
            try {
                swatches.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int x = ROUTE_SWATCH_GAP / 2;
                int y = (getHeight() - ROUTE_SWATCH_SIZE) / 2;
                for (Color color : ROUTE_COLORS) {
                    swatches.setColor(routeColorInUse(color) ? color : mutedRouteColor(color));
                    swatches.fillOval(x, y, ROUTE_SWATCH_SIZE, ROUTE_SWATCH_SIZE);
                    swatches.setColor(Color.DARK_GRAY);
                    swatches.drawOval(x, y, ROUTE_SWATCH_SIZE, ROUTE_SWATCH_SIZE);
                    x += ROUTE_SWATCH_SIZE + ROUTE_SWATCH_GAP;
                }
            } finally {
                swatches.dispose();
            }
        }
    };

    private Airport pressedAirport;

    // keep tolerance consistent in pixels even as scale changes
    private static final double CLICK_TOLERANCE_PX = 5;
    private Route pressedRoute;
    private Point2D clickStart;
    private Point2D clickEnd;

    private Route selectedRoute;
    private Airport pressedRemove = null;

    private static final Color DROP_TARGET_COLOR = new Color(21, 128, 110);
    // null airplane => dragged from fleet
    private record PlaneDrag(Point start, Airplane airplane) {}
    private PlaneDrag planeDrag;
    private Point planeDragPoint;
    private Route planeDropRoute;
    private JButton fleetButton;
    private final JComponent planeDragPreview = new JComponent() {
        @Override
        public boolean contains(int x, int y) {
            return false;
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (planeDragPoint == null) {
                return;
            }
            Point point = SwingUtilities.convertPoint(GamePanel.this, planeDragPoint, this);
            Graphics2D preview = (Graphics2D) g.create();
            try {
                preview.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Airplane.drawIcon(preview, point.x, point.y, 0.85);
            } finally {
                preview.dispose();
            }
        }
    };

    private enum RoundStatus { INACTIVE, RUNNING, PAUSED, SUSPENDED }

    private RoundStatus roundStatus = RoundStatus.INACTIVE;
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

    public GamePanel(JLabel status, JLabel freePlanesLabel, JLabel passengersDeliveredLabel,
            IntConsumer loseCallback) {
        this(new GameState(), status, freePlanesLabel, passengersDeliveredLabel, loseCallback);
    }

    GamePanel(GameState game, JLabel status, JLabel freePlanesLabel,
            JLabel passengersDeliveredLabel, IntConsumer loseCallback) {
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
                if (!canEditRound()) {
                    return;
                }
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
                            pressedAirport = endpoint == START ? selectedRoute.getFirst()
                                                               : selectedRoute.getLast();
                            clickEnd = mapPoint;
                            repaint();
                            return;
                        }
                    }
                }

                // Give route edit handles priority when they overlap an airplane.
                if (fleetButton != null && SwingUtilities.isLeftMouseButton(m)) {
                    Airplane airplane = airplaneAt(mapPoint);
                    if (airplane != null) {
                        planeDrag = new PlaneDrag(m.getPoint(), airplane);
                        clickStart = pixelPoint;
                        pressedRoute = routeAt(mapPoint);
                        if (pressedRoute == null) {
                            pressedRoute = game.routes()
                                                   .stream()
                                                   .filter(airplane::onRoute)
                                                   .findFirst()
                                                   .orElse(null);
                        }
                        return;
                    }
                }

                // for making new route
                Airport airport = airportAt(mapPoint);
                if (airport != null) {
                    if (availableRouteColor() != null) {
                        pressedAirport = airport;
                        clickEnd = mapPoint;
                    }
                    return;
                }

                // for extending current route

                // for selecting route
                clickStart = pixelPoint;
                pressedRoute = routeAt(mapPoint);
            }

            @Override
            public void mouseDragged(MouseEvent m) {
                if (!canEditRound()) {
                    return;
                }
                if (planeDrag != null) {
                    movePlaneDrag(m.getPoint());
                    return;
                }
                Point2D pixelPoint = m.getPoint();
                Point2D mapPoint = toMapPoint(pixelPoint);
                if (pressedAirport != null) {
                    clickEnd.setLocation(mapPoint);
                    repaint();
                } else if (clickStart != null
                        && clickStart.distance(pixelPoint) > CLICK_TOLERANCE_PX) {
                    pressedRoute = null;
                    clickStart = null;
                }
            }

            @Override
            public void mouseReleased(MouseEvent m) {
                if (!canEditRound()) {
                    return;
                }
                if (planeDrag != null) {
                    boolean dragged = planeDragPoint != null;
                    finishPlaneDrag(m.getPoint());
                    if (dragged) {
                        clickStart = null;
                        pressedRoute = null;
                        return;
                    }
                }
                Point2D pixelPoint = m.getPoint();
                Point2D mapPoint = toMapPoint(pixelPoint);

                if (pressedRemove != null) {
                    if (clickStart != null && clickStart.distance(pixelPoint) <= CLICK_TOLERANCE_PX
                            && pressedRemove.inRemove(mapPoint)) {
                        if (game.removeStop(selectedRoute, pressedRemove)) {
                            selectedRoute = null;
                            routeColorStrip.repaint();
                        }
                    }
                    pressedRemove = null;
                    clickStart = null;
                    repaint();
                    return;
                }

                if (pressedAirport != null) {
                    Airport airport = isExposedMapPoint(m.getPoint()) ? airportAt(mapPoint) : null;
                    if (airport != null) {
                        Route newRoute = applyRouteDrop(airport);
                        if (newRoute != null) {
                            selectedRoute = newRoute;
                        }
                    }
                    pressedAirport = null;
                } else if (clickStart != null
                        && clickStart.distance(pixelPoint) <= CLICK_TOLERANCE_PX) {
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
        roundStatus = RoundStatus.INACTIVE;
        timer.stop();
        clearGestures();
    }

    boolean pauseRound() {
        if (roundStatus != RoundStatus.RUNNING) {
            return false;
        }
        roundStatus = RoundStatus.PAUSED;
        timer.stop();
        clearGestures();
        return true;
    }

    void suspendRound() {
        if (roundStatus != RoundStatus.PAUSED) {
            return;
        }
        roundStatus = RoundStatus.SUSPENDED;
        clearGestures();
    }

    boolean hasSuspendedRound() {
        return roundStatus == RoundStatus.SUSPENDED;
    }

    boolean isPaused() {
        return roundStatus == RoundStatus.PAUSED;
    }

    private boolean canEditRound() {
        return roundStatus == RoundStatus.RUNNING || roundStatus == RoundStatus.PAUSED;
    }

    void resumeRound() {
        if (roundStatus != RoundStatus.PAUSED && roundStatus != RoundStatus.SUSPENDED) {
            return;
        }
        roundStatus = RoundStatus.RUNNING;
        lastNanoTime = System.nanoTime();
        timer.start();
    }

    public void startNewGame(MapDefinition map) {
        game.startNewGame(map);
        currentColor = 0;
        startRoundView();
    }

    AirMap.SavedGame captureRound() {
        return new AirMap.SavedGame(game.snapshot(), currentColor);
    }

    void loadRound(AirMap.SavedGame saved) {
        game = GameState.restore(saved.state());
        currentColor = saved.nextRouteColor() % ROUTE_COLORS.size();
        startRoundView();
    }

    private void startRoundView() {
        clearGestures();
        selectedRoute = null;
        updateHud();
        roundStatus = RoundStatus.PAUSED;
        resumeRound();
        repaint();
    }

    private void clearGestures() {
        clearPlaneDrag();
        draggedEndpoint = null;
        pressedAirport = null;
        pressedRoute = null;
        clickStart = null;
        clickEnd = null;
        pressedRemove = null;
        repaint();
    }

    private void updateHud() {
        freePlanesLabel.setText("Free planes: " + game.getFreePlanes());
        passengersDeliveredLabel.setText("Passengers delivered: " + game.getCompletedJourneys());
        routeColorStrip.repaint();
        if (fleetButton != null) {
            fleetButton.repaint();
        }
    }

    JComponent getRouteColorStrip() {
        return routeColorStrip;
    }

    JButton createFleetButton() {
        fleetButton = new JButton() {
            @Override
            public boolean contains(int x, int y) {
                double radius = Math.min(getWidth(), getHeight()) / 2.0;
                return Point2D.distance(x, y, getWidth() / 2.0, getHeight() / 2.0) < radius;
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D button = (Graphics2D) g.create();
                try {
                    button.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int size = Math.min(getWidth(), getHeight()) - 4;
                    int x = (getWidth() - size) / 2;
                    int y = (getHeight() - size) / 2;
                    button.setColor(game.getFreePlanes() > 0 ? Color.BLACK : Color.GRAY);
                    button.fillOval(x, y, size, size);
                    if (isFleetRecallTarget(planeDragPoint)) {
                        button.setColor(DROP_TARGET_COLOR);
                        button.setStroke(new BasicStroke(3f));
                        button.drawOval(x, y, size, size);
                    }
                    Airplane.drawIcon(button, getWidth() / 2.0, getHeight() / 2.0, size / 80.0);
                } finally {
                    button.dispose();
                }
            }
        };
        fleetButton.setOpaque(false);
        fleetButton.setContentAreaFilled(false);
        fleetButton.setBorderPainted(false);
        fleetButton.setToolTipText(
                "Drag a plane onto a route, or drag a flying plane here to recall it");
        fleetButton.getAccessibleContext().setAccessibleName("Fleet plane");

        MouseAdapter fleetMouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (canEditRound() && game.getFreePlanes() > 0
                        && SwingUtilities.isLeftMouseButton(event)) {
                    planeDrag = new PlaneDrag(toPanelPoint(event), null);
                }
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                if (planeDrag != null) {
                    movePlaneDrag(toPanelPoint(event));
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (planeDrag != null) {
                    finishPlaneDrag(toPanelPoint(event));
                }
            }
        };
        fleetButton.addMouseListener(fleetMouse);
        fleetButton.addMouseMotionListener(fleetMouse);
        return fleetButton;
    }

    JComponent getPlaneDragPreview() {
        return planeDragPreview;
    }

    private Point toPanelPoint(MouseEvent event) {
        return SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), this);
    }

    private Airplane airplaneAt(Point2D point) {
        List<Airplane> airplanes = game.airplanes();
        for (int i = airplanes.size() - 1; i >= 0; i--) {
            Airplane airplane = airplanes.get(i);
            if (game.canRecallPlane(airplane) && airplane.contains(point)) {
                return airplane;
            }
        }
        return null;
    }

    private void movePlaneDrag(Point point) {
        if (planeDragPoint == null && planeDrag.start().distance(point) <= CLICK_TOLERANCE_PX) {
            return;
        }
        planeDragPoint = point;
        planeDropRoute = planeDrag.airplane() == null ? routeUnderPlane(point) : null;
        repaintPlaneDrag();
    }

    private void finishPlaneDrag(Point point) {
        if (planeDragPoint != null && canEditRound()) {
            if (planeDrag.airplane() == null) {
                Route route = routeUnderPlane(point);
                if (route != null) {
                    game.assignPlane(route, nearestStop(route, toMapPoint(point)));
                    updateHud();
                }
            } else if (isFleetRecallTarget(point)) {
                game.requestPlaneRecall(planeDrag.airplane());
            }
        }
        clearPlaneDrag();
    }

    private Route routeUnderPlane(Point point) {
        if (game.getFreePlanes() <= 0 || !isExposedMapPoint(point)) {
            return null;
        }

        Point2D mapPoint = toMapPoint(point);
        if (selectedRoute != null && selectedRoute.contains(mapPoint)) {
            return selectedRoute;
        }
        return routeAt(mapPoint);
    }

    private Route routeAt(Point2D mapPoint) {
        List<Route> routes = game.routes();
        for (int i = routes.size() - 1; i >= 0; i--) {
            Route route = routes.get(i);
            if (route.contains(mapPoint)) {
                return route;
            }
        }
        return null;
    }

    private boolean isExposedMapPoint(Point point) {
        if (!contains(point)) {
            return false;
        }
        if (getParent() == null) {
            return true;
        }
        Point layerPoint = SwingUtilities.convertPoint(this, point, getParent());
        return SwingUtilities.getDeepestComponentAt(getParent(), layerPoint.x, layerPoint.y)
                == this;
    }

    private Airport nearestStop(Route route, Point2D point) {
        Airport nearest = route.getFirst();
        double distance = point.distanceSq(nearest.center().getX(), nearest.center().getY());
        for (Airport stop : route) {
            double candidate = point.distanceSq(stop.center().getX(), stop.center().getY());
            if (candidate < distance) {
                nearest = stop;
                distance = candidate;
            }
        }
        return nearest;
    }

    private boolean isFleetRecallTarget(Point point) {
        return point != null && planeDrag != null && game.canRecallPlane(planeDrag.airplane())
                && fleetButton.contains(SwingUtilities.convertPoint(this, point, fleetButton));
    }

    private void clearPlaneDrag() {
        if (planeDrag == null) {
            return;
        }
        planeDrag = null;
        planeDragPoint = null;
        planeDropRoute = null;
        repaintPlaneDrag();
    }

    private void repaintPlaneDrag() {
        planeDragPreview.repaint();
        if (fleetButton != null) {
            fleetButton.repaint();
        }
        repaint();
    }

    Airport airportAt(Point2D point) {
        for (Airport airport : game.airports()) {
            if (airport.contains(point)) {
                return airport;
            }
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
        if (roundStatus != RoundStatus.RUNNING) {
            return;
        }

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
        if (pressedAirport.equals(airport)) {
            return null;
        }

        Color color = availableRouteColor();
        if (color == null) {
            return null;
        }
        Route route = new Route(List.of(pressedAirport, airport), color);
        currentColor = (ROUTE_COLORS.indexOf(color) + 1) % ROUTE_COLORS.size();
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

    private Color availableRouteColor() {
        if (game.routes().size() >= ROUTE_COLORS.size()) {
            return null;
        }
        for (int i = 0; i < ROUTE_COLORS.size(); i++) {
            Color color = ROUTE_COLORS.get((currentColor + i) % ROUTE_COLORS.size());
            if (!routeColorInUse(color)) {
                return color;
            }
        }
        return null;
    }

    private boolean routeColorInUse(Color color) {
        return game.routes().stream().anyMatch(route -> route.getColor().equals(color));
    }

    private Color mutedRouteColor(Color color) {
        return new Color((color.getRed() + 3 * 190) / 4, (color.getGreen() + 3 * 190) / 4,
                (color.getBlue() + 3 * 190) / 4);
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
                    RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Graphics2D gt = (Graphics2D) g2d.create(); // for transparency of retiring routes
            try {
                gt.setComposite(
                        AlphaComposite.SrcOver.derive(0.25f)); // sets to 25% opacity hopefully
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
            if (planeDropRoute != null) {
                planeDropRoute.drawSelected(g2d, DROP_TARGET_COLOR);
            }

            if (pressedAirport != null) {
                Leg preview = new Leg(pressedAirport.center(), clickEnd);
                g2d.setColor(Color.BLACK);
                preview.outline(g2d);
                g2d.setColor(draggedEndpoint == null ? availableRouteColor()
                                                     : selectedRoute.getColor());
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
        return Math.min(getWidth() / (double) DEFAULT_WIDTH, getHeight() / (double) DEFAULT_HEIGHT);
    }

    private Point2D toMapPoint(Point2D p) {
        double scale = mapRatio();
        Point2D offset = calcOffset(scale);
        return new Point2D.Double(
                (p.getX() - offset.getX()) / scale, (p.getY() - offset.getY()) / scale);
    }
}
