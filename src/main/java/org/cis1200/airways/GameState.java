package org.cis1200.airways;

import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

import static org.cis1200.airways.Route.Endpoint.START;

final class GameState {
    static final int MAP_WIDTH = 1600;
    static final int MAP_HEIGHT = 900;
    private static final double ROUTE_LANE_SPACING = 12;

    static final double INITIAL_SPAWN_INTERVAL = 3;
    private static final double MIN_SPAWN_INTERVAL = 1.5;
    private static final double SPAWN_INTERVAL_STEP = 0.25;
    private static final double SECONDS_PER_MINUTE = 60;
    private static final int MAX_PLANE_AWARDS = 4;
    private static final int MIN_SPAWN = 1;
    private static final int MAX_SPAWN = 3;
    private static final int STARTING_PLANES = 2;

    private final List<Airport> airports = new ArrayList<>();
    private final List<Airplane> airplanes = new ArrayList<>();
    private final List<Route> routes = new ArrayList<>();
    private final List<Route> retiringRoutes = new ArrayList<>();
    private final ArrayDeque<AirportSpec> pending = new ArrayDeque<>();
    private final Map<Airport, Set<Airport>> graph = new HashMap<>();
    private final Random random = new Random();

    private record ItineraryKey(Airport origin, Airport destination) {}
    private final Map<ItineraryKey, List<Airport>> itineraryCache = new HashMap<>();

    private int freePlanes;
    private int completedJourneys;
    private double spawnTimer;
    private double gameElapsed;
    private boolean gameOver;

    record Snapshot(List<Airport> airports, List<Airplane> airplanes, List<Route> routes,
            List<Route> retiringRoutes, List<AirportSpec> pending, int freePlanes,
            int completedJourneys, double elapsed, double spawnTimer) {}

    Snapshot snapshot() {
        return new Snapshot(List.copyOf(airports), List.copyOf(airplanes), List.copyOf(routes),
                List.copyOf(retiringRoutes), List.copyOf(pending), freePlanes, completedJourneys,
                gameElapsed, spawnTimer);
    }

    static GameState restore(Snapshot saved) {
        GameState game = new GameState();
        game.airports.addAll(saved.airports());
        game.airplanes.addAll(saved.airplanes());
        game.routes.addAll(saved.routes());
        game.retiringRoutes.addAll(saved.retiringRoutes());
        game.pending.addAll(saved.pending());
        game.freePlanes = saved.freePlanes();
        game.completedJourneys = saved.completedJourneys();
        game.gameElapsed = saved.elapsed();
        game.spawnTimer = saved.spawnTimer();
        game.rebuildConnections();
        game.rebuildRouteLanes();
        return game;
    }

    void startNewGame(MapDefinition map) {
        reset();
        pending.addAll(map.airports());
        openDueAirports();
    }

    private void reset() {
        airports.clear();
        airplanes.clear();
        routes.clear();
        retiringRoutes.clear();
        graph.clear();
        pending.clear();
        itineraryCache.clear();

        freePlanes = STARTING_PLANES;
        completedJourneys = 0;
        spawnTimer = 0;
        gameElapsed = 0;
        gameOver = false;
    }

    List<Airport> airports() {
        return Collections.unmodifiableList(airports);
    }

    List<Airplane> airplanes() {
        return Collections.unmodifiableList(airplanes);
    }

    List<Route> routes() {
        return Collections.unmodifiableList(routes);
    }

    List<Route> retiringRoutes() {
        return Collections.unmodifiableList(retiringRoutes);
    }

    int getFreePlanes() {
        return freePlanes;
    }

    int getCompletedJourneys() {
        return completedJourneys;
    }

    boolean isGameOver() {
        return gameOver;
    }

    private void openDueAirports() {
        while (!pending.isEmpty() && pending.peekFirst().opensAtSeconds() <= gameElapsed) {
            openAirport(pending.removeFirst());
        }
    }

    private void openAirport(AirportSpec spec) {
        double x = spec.normX() * MAP_WIDTH;
        double y = spec.normY() * MAP_HEIGHT;

        airports.add(new Airport(x, y));
    }

    void advance(double elapsed) {
        if (gameOver) {
            return;
        }

        spawnTimer += elapsed;
        int previousAwards = planeAwardsAt(gameElapsed);
        gameElapsed += elapsed;
        freePlanes += planeAwardsAt(gameElapsed) - previousAwards;
        openDueAirports();
        spawnDuePassengers();

        // using explicit iterator bc for-each would throw ConcurrentModificationException
        // and regular for loop would have to account for changing final index
        boolean planeLanded = false;
        Iterator<Airplane> airplanesIterator = airplanes.iterator();
        while (airplanesIterator.hasNext()) {
            Airplane airplane = airplanesIterator.next();
            if (airplane.canReturnToFleet()) {
                airplanesIterator.remove();
                freePlanes++;
                buildAirportGraph();
            } else {
                boolean wasGrounded = airplane.grounded();
                completedJourneys += airplane.advance(elapsed);
                if (!wasGrounded && airplane.grounded()) {
                    planeLanded = true;
                    refreshWaitingItineraries(airplane.getLastAirport());
                }
            }
        }

        // we pray to code actions to teach us tricks like this
        boolean routeFinishedRetiring = retiringRoutes.removeIf(route
                -> airplanes.stream().noneMatch(
                        airplane -> airplane.onRoute(route) && !airplane.grounded()));
        if (planeLanded || routeFinishedRetiring) {
            rebuildRouteLanes();
        }

        gameOver = airports.stream().anyMatch(Airport::overflowed);
    }

    private void spawnDuePassengers() {
        double interval = nextSpawnInterval();
        while (spawnTimer >= interval) {
            spawnTimer -= interval;
            int numSpawned = random.nextInt(MIN_SPAWN, MAX_SPAWN + 1);
            for (int i = 0; i < numSpawned; i++) {
                spawnPassenger();
            }
            interval = nextSpawnInterval();
        }
    }

    private double nextSpawnInterval() {
        // The last batch starts the next countdown, even if a tick covers several batches.
        double lastSpawnTime = Math.max(0, gameElapsed - spawnTimer);
        double minutes = Math.floor(lastSpawnTime / SECONDS_PER_MINUTE);
        return Math.max(MIN_SPAWN_INTERVAL, INITIAL_SPAWN_INTERVAL - minutes * SPAWN_INTERVAL_STEP);
    }

    private int planeAwardsAt(double elapsed) {
        return Math.min(MAX_PLANE_AWARDS, (int) (elapsed / SECONDS_PER_MINUTE));
    }

    void addRoute(Route route) {
        routes.add(route);
        rebuildRouteLanes();
        assignPlane(route);
    }

    void extendRoute(Route route, Route.Endpoint endpoint, Airport airport) {
        Airport opposite = endpoint == START ? route.getLast() : route.getFirst();
        if (airport.equals(opposite)) {
            if (!route.closeLoop()) {
                return;
            }
        } else if (!route.contains(airport)) {
            if (endpoint == START) {
                route.addFirst(airport);
            } else {
                route.addLast(airport);
            }
        } else {
            return;
        }
        rebuildRouteLanes();
        buildAirportGraph();
    }

    // Removing a stop from a two-stop route retires the route.
    boolean removeStop(Route route, Airport airport) {
        boolean routeRemoved = route.numStops() <= 2;
        if (routeRemoved) {
            retiringRoutes.add(route);
            routes.remove(route);
            requestRecall(route, true);
        } else {
            route.remove(airport);
        }
        rebuildRouteLanes();
        buildAirportGraph();
        return routeRemoved;
    }

    private record SharedLeg(Point2D start, Point2D end) {
        SharedLeg(Leg leg) {
            this(leg.start(), leg.end());
        }

        SharedLeg {
            // Give both directions of a leg the same lane order.
            if (start.getX() > end.getX()
                    || (start.getX() == end.getX() && start.getY() > end.getY())) {
                Point2D first = start;
                start = end;
                end = first;
            }
        }
    }

    private void rebuildRouteLanes() {
        Map<SharedLeg, Map<Route, List<Leg>>> lanes = new HashMap<>();
        registerRouteLanes(lanes, routes);
        registerRouteLanes(lanes, retiringRoutes);
        for (Airplane airplane : airplanes) {
            Leg leg = airplane.currentLeg();
            if (leg != null) {
                // Route edits and save loading can leave the plane holding a separate Leg.
                registerLane(lanes, airplane.flight().route(), leg);
            }
        }
        for (var entry : lanes.entrySet()) {
            Map<Route, List<Leg>> shared = entry.getValue();
            double offset = -(shared.size() - 1) * ROUTE_LANE_SPACING / 2;
            for (List<Leg> lane : shared.values()) {
                for (Leg leg : lane) {
                    leg.setLaneOffset(
                            leg.start().equals(entry.getKey().start()) ? offset : -offset);
                }
                offset += ROUTE_LANE_SPACING;
            }
        }
    }

    private void registerRouteLanes(
            Map<SharedLeg, Map<Route, List<Leg>>> lanes, List<Route> registeredRoutes) {
        for (Route route : registeredRoutes) {
            for (int i = 0; i < route.numLegs(); i++) {
                registerLane(lanes, route, route.legAt(i));
            }
        }
    }

    private void registerLane(Map<SharedLeg, Map<Route, List<Leg>>> lanes, Route route, Leg leg) {
        lanes.computeIfAbsent(new SharedLeg(leg), key -> new LinkedHashMap<>())
                .computeIfAbsent(route, key -> new ArrayList<>())
                .add(leg);
    }

    void assignPlane(Route route) {
        if (route != null) {
            assignPlane(route, route.getFirst());
        }
    }

    boolean assignPlane(Route route, Airport start) {
        if (gameOver || freePlanes <= 0 || !routes.contains(route) || !route.contains(start)) {
            return false;
        }
        airplanes.add(new Airplane(route, start));
        freePlanes--;
        buildAirportGraph();
        return true;
    }

    boolean canRecallPlane(Airplane airplane) {
        return !gameOver && airplanes.contains(airplane) && !airplane.recalled();
    }

    boolean requestPlaneRecall(Airplane airplane) {
        if (!canRecallPlane(airplane)) {
            return false;
        }
        airplane.markForRemoval();
        return true;
    }

    void requestRecall(Route route) {
        requestRecall(route, false);
    }

    // doesn't actually unassign, just marks for advance to remove it at next landing
    private void requestRecall(Route route, boolean recallAll) {
        if (route == null) {
            return;
        }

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
        //
        // hard to believe they do the same thing
    }

    private void buildAirportGraph() {
        rebuildConnections();
        airports.forEach(airport -> refreshWaitingItineraries(airport));
    }

    private void rebuildConnections() {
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
                if (!airplane.onRoute(route)) {
                    continue;
                }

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

            if (!forward && !backward) {
                continue;
            }

            int stopCount = route.numStops();
            for (int i = 0; i < route.numLegs(); i++) {
                Airport first = route.get(i);
                Airport second = route.get((i + 1) % stopCount);

                if (forward) {
                    addConnection(first, second);
                }
                if (backward) {
                    addConnection(second, first);
                }
            }
        }

        itineraryCache.clear();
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

    List<Airport> findItinerary(Airport origin, Airport destination) {
        // i can't believe some of these methods you find
        // they genuinely have methods for everything
        return itineraryCache.computeIfAbsent(new ItineraryKey(origin, destination),
                key -> List.copyOf(searchItinerary(key.origin(), key.destination())));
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
                    itinerary.add(0, stop);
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

    private void planTrip(Passenger passenger, Airport fromAirport) {
        passenger.setItinerary(findItinerary(fromAirport, passenger.getDestination()));
    }

    private void addConnection(Airport start, Airport end) {
        if (!graph.containsKey(start)) {
            graph.put(start, new HashSet<Airport>(Set.of(end)));
        } else {
            graph.get(start).add(end);
        }
    }

    private void spawnPassenger() {
        int airportCount = airports.size();
        if (airportCount < 2) {
            return;
        }

        int originIndex = random.nextInt(airportCount);
        int destinationIndex = random.nextInt(airportCount - 1);

        // to ensure origin and dest don't overlap
        if (destinationIndex >= originIndex) {
            destinationIndex++;
        }

        Airport origin = airports.get(originIndex);
        Airport destination = airports.get(destinationIndex);

        addPassenger(origin, destination);
    }

    Passenger addPassenger(Airport origin, Airport destination) {
        Passenger passenger = new Passenger(destination);
        planTrip(passenger, origin);
        origin.enqueuePassenger(passenger);
        return passenger;
    }
}
