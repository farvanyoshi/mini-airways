package org.cis1200.airways;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.event.MouseAdapter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.Queue;
import java.util.Random;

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

    // was noticing that old way of calculating bfs for every passenger was causing some slowdown,
    // so this is bfs cache
    // the code lazily evaluates itineraries and caches whatever it finds
    private record ItineraryKey(Airport origin, Airport destination) {}
    private final Map<ItineraryKey, List<Airport>> itineraryCache = new HashMap<>();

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

    public static final int DEFAULT_WIDTH = 1600;
    public static final int DEFAULT_HEIGHT = 900;

    public static final int INTERVAL = 20;

    private static final double NS_PER_S = 1e9;

    private static final double SPAWN_INTERVAL = 3;

    private static final int MIN_SPAWN = 2;
    private static final int MAX_SPAWN = 6;

    private final Timer timer;
    private long lastNanoTime;

    private int freePlanes;

    private JLabel freePlanesLabel;
    private final JLabel passengersDeliveredLabel;

    public int completedJourneys;

    private Map<Airport, Set<Airport>> graph = new HashMap<>();

    private final Random random = new Random();

    private double spawnTimer = 0;

    private List<Route> retiringRoutes = new ArrayList<>();

    private IntConsumer onGameOver;

    private ArrayDeque<AirportSpec> pending = new ArrayDeque<>();
    double gameElapsed;

    public GamePanel(JLabel status, JLabel freePlanesLabel, JLabel passengersDeliveredLabel, IntConsumer loseCallback) {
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
                for (Route route : routes) {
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
                        if (selectedRoute.numStops() <= 2) {
                            deleteRoute(selectedRoute);
                        } else {
                            selectedRoute.remove(pressedRemove);
                            buildAirportGraph();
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
        this.completedJourneys = 0;
        buildAirportGraph();
    }
    
    private void deleteRoute(Route route) {
        retiringRoutes.add(route);
        routes.remove(route);
        if (selectedRoute == route) selectedRoute = null;
        requestRecall(route, true);
        buildAirportGraph();
    }

    void stopGame() {
        playing = false;
        timer.stop();
    }

    private void startClock() {
        playing = true;
        lastNanoTime = System.nanoTime();
        timer.start();
    }

    public void startNewGame(MapDefinition map) {
        airports.clear();
        airplanes.clear();
        routes.clear();
        retiringRoutes.clear();
        graph.clear();
        pending.clear();
        itineraryCache.clear();

        draggedEndpoint = null;
        pressedAirport = null;
        pressedRoute = null;
        clickStart = null;
        clickEnd = null;
        selectedRoute = null;
        pressedRemove = null;

        completedJourneys = 0;
        passengersDeliveredLabel.setText("Passengers delivered: 0");
        spawnTimer = 0;
        gameElapsed = 0;

        pending.addAll(map.airports());
        openDueAirports();

        setFreePlanes(2);
        startClock();
    }

    private void openDueAirports() {
        while (!pending.isEmpty() && pending.peekFirst().opensAtSeconds() <= gameElapsed) {
            openAirport(pending.removeFirst());
        }
    }

    private void openAirport(AirportSpec spec) {
        double x = spec.normX() * DEFAULT_WIDTH;
        double y = spec.normY() * DEFAULT_HEIGHT;

        airports.add(new Airport(x, y));
    }

    Airport airportAt(Point2D point) {
        for (Airport airport : airports) {
            if (airport.contains(point)) return airport;
        }
        return null;
    }

    // was used in earlier testing before routes and airplanes could be added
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

        buildAirportGraph();

        Passenger testPassenger = new Passenger(airport[2]);
        planTrip(testPassenger, airport[0]);

        airport[0].enqueuePassenger(testPassenger);


        startClock();
        status.setText("Running...");

        requestFocusInWindow();
    }

    private void tick() {
        long now = System.nanoTime();
        double elapsed = (now - lastNanoTime) / NS_PER_S;
        lastNanoTime = now;
        advanceGame(elapsed);
    }

    void advanceGame(double elapsed) {
        if (!playing) return;

        spawnTimer += elapsed;
        gameElapsed += elapsed;
        openDueAirports();
        while (spawnTimer >= SPAWN_INTERVAL) {
            spawnTimer -= SPAWN_INTERVAL;
            int numSpawned = random.nextInt(MIN_SPAWN, MAX_SPAWN + 1);
            for (int i = 0; i < numSpawned; i++) {
                spawnPassenger();
            }
        }

        // using explicit iterator bc for-each would throw ConcurrentModificationException
        // and regular for loop would have to account for changing final index
        Iterator<Airplane> airplanesIterator = airplanes.iterator();
        while (airplanesIterator.hasNext()) {
            Airplane airplane = airplanesIterator.next();
            if (airplane.canReturnToFleet()) {
                airplanesIterator.remove();
                setFreePlanes(freePlanes + 1);
                buildAirportGraph();
            } else {
                boolean wasGrounded = airplane.grounded();
                completedJourneys += airplane.advance(elapsed);
                if (!wasGrounded && airplane.grounded()) {
                    refreshWaitingItineraries(airplane.getLastAirport());
                }
                passengersDeliveredLabel.setText("Passengers delivered: " + completedJourneys);
            }
        }

        // we pray to code actions to teach us tricks like this
        retiringRoutes.removeIf(route ->
            airplanes.stream().noneMatch(airplane ->
                airplane.onRoute(route) && !airplane.grounded()
            )
        );

        // first time making a stream entirely on my own (not even google), plz work
        if (airports.stream().anyMatch(airport -> airport.overflowed())) {
            stopGame();

            // callback to RunMiniAirways to do all the "ya lose" stuff
            onGameOver.accept(completedJourneys);
        }

        repaint();
    }

    private Route applyRouteDrop(Airport airport) {
        Route newRoute = null;
        if (draggedEndpoint == null) {
            if (pressedAirport.equals(airport)) return null;
            newRoute = createRoute(List.of(pressedAirport, airport));
            routes.add(newRoute);
            assignPlane(newRoute);
            buildAirportGraph();
            return newRoute;
        }
        
        Airport opposite = draggedEndpoint == START ? selectedRoute.getLast() : selectedRoute.getFirst();
        if (airport.equals(opposite)) {
            selectedRoute.closeLoop();
            buildAirportGraph();
        } else if (!selectedRoute.contains(airport)) {
            if (draggedEndpoint == START) {
                selectedRoute.addFirst(airport);
            } else {
                selectedRoute.addLast(airport);
            }
            buildAirportGraph();
        }
        return null;
    }

    private void assignPlane(Route route) {
        if (route == null || freePlanes <= 0) return;
        airplanes.add(new Airplane(route));
        setFreePlanes(freePlanes - 1);
        buildAirportGraph();
    }

    public void assignPlaneToSelected() {
        assignPlane(selectedRoute);
    }

    // doesn't actually unassign, just marks for tick to remove it at next landing
    private void requestRecall(Route route, boolean recallAll) {
        if (route == null) return;

        // genuine black magic
        airplanes.stream()
            .filter(airplane -> airplane.onRoute(route) && !airplane.recalled())
            .limit(recallAll ? airplanes.size() : 1)
            .forEach(Airplane::markForRemoval);

        // for my own future reference here is the old code
        //
        // for (Airplane airplane : airplanes) {
        //     if (airplane.onRoute(route) && !airplane.recalled()) {
        //         airplane.markForRemoval();
        //         if (!recallAll) break;
        //     }
        // }
    }

    public void requestRecallFromSelected() {
        requestRecall(selectedRoute, false);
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
                for (Drawable route : retiringRoutes) {
                    route.draw(gt);
                }
            } finally {
                gt.dispose();
            }

            // Draw routes, then airports, then airplanes, to
            // ensure objects don't overlap in unintended ways
            for (Drawable route : routes) {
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
            
            for (Drawable airport : airports) {
                airport.draw(g2d);
            }
            
            for (Drawable airplane : airplanes) {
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

    public int getFreePlanes() {
        return freePlanes;
    }

    private void setFreePlanes(int count) {
        freePlanes = count;
        freePlanesLabel.setText("Free planes: " + freePlanes);
    }

    // idk why, but writing this function felt like word salad
    // i have no clue if this works
    public void buildAirportGraph() {
        graph.clear();

        // ew nasty double for loop
        // oh no O(n^2) time complexity
        // ig i don't allocate enough objects for that to matter tho
        for (Route route : routes) {
            // to check which direction the connections need to be build on the loop
            boolean loop = route.isLoop();
            boolean forward = false;
            boolean backward = false;

            for (Airplane airplane : airplanes) {
                if (!airplane.onRoute(route)) continue;

                if (!loop) {
                    forward = true;
                    backward = true;
                    break;
                }

                if (airplane.getDirection() > 0) {
                    forward = true;
                } else {
                    backward = true;
                }

            }

            if (!forward && !backward) continue;

            int stopCount = route.numStops();
            for (int i = 0; i < route.numLegs(); i++) {
                Airport first = route.get(i);
                Airport second = route.get((i + 1) % stopCount);

                if (forward) addConnection(first, second);
                if (backward) addConnection(second, first);
            }
        }

        itineraryCache.clear();

        // turned this into a stream for fun
        airports.forEach(airport -> refreshWaitingItineraries(airport));
    }

    private void refreshWaitingItineraries(Airport airport) {
        for (Passenger passenger : airport.waitingPassengers()) {
            List<Airport> remaining = passenger.remainingStops();
            if (remaining.isEmpty()) {
                planTrip(passenger, airport);
                continue;
            }
            Airport from = airport;
            for (Airport to : remaining) {
                if (!graph.getOrDefault(from, Set.of()).contains(to)) {
                    planTrip(passenger, airport);
                    break;
                }
                from = to;
            }
        }
    }

    public List<Airport> findItinerary(Airport origin, Airport destination) {
        // i can't believe some of these methods you find
        // they genuinely have methods for everything
        return itineraryCache.computeIfAbsent(
            new ItineraryKey(origin, destination),
            key -> List.copyOf(searchItinerary(key.origin(), key.destination()))
        );
    }

    private List<Airport> searchItinerary(Airport start, Airport destination) {
        Queue<Airport> searchEdge = new ArrayDeque<>();
        Map<Airport, Airport> visitedPaths = new HashMap<>();

        searchEdge.add(start);
        visitedPaths.put(start, start);

        while (!searchEdge.isEmpty()) {
            Airport current = searchEdge.poll();

            if (current == destination) {
                List<Airport> itinerary = new ArrayList<>();
                // backtrack through previous to find path back
                for (Airport stop = destination; stop != start; stop = visitedPaths.get(stop)) {
                    itinerary.addFirst(stop);
                }
                return itinerary;
            }

            // getOrDefault allows for easier handling of failure case i think
            for (Airport neighbor : graph.getOrDefault(current, Set.of())) {
                if (!visitedPaths.containsKey(neighbor)) {
                    visitedPaths.put(neighbor, current);
                    searchEdge.add(neighbor);
                }
            }
        }

        return List.of();
    }

    public void planTrip(Passenger passenger, Airport fromAirport) {
        passenger.setItinerary(findItinerary(fromAirport, passenger.getDestination()));
    }

    private void addConnection(Airport start, Airport end) {
        if (!graph.containsKey(start)) {
            graph.put(start, new HashSet<Airport>(Set.of(end)));
        } else {
            graph.get(start).add(end);
        }
    }

    private void spawnPassenger()  {
        int airportCount = airports.size();
        if (airportCount < 2) return;

        int originIndex = random.nextInt(airportCount);
        int destinationIndex = random.nextInt(airportCount - 1);

        // to ensure origin and dest don't overlap
        if (destinationIndex >= originIndex) destinationIndex++;

        Airport origin = airports.get(originIndex);
        Airport destination = airports.get(destinationIndex);

        Passenger newPassenger = new Passenger(destination);
        planTrip(newPassenger, origin);
        origin.enqueuePassenger(newPassenger);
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
