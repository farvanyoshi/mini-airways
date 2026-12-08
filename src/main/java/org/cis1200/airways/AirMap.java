package org.cis1200.airways;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

final class AirMap {
    record SavedGame(GameState.Snapshot state, int nextRouteColor) {}

    private enum RouteStatus { ACTIVE, RETIRING, DETACHED }

    private record Row(int line, String[] fields) {
        String field(int index) {
            return fields[index].strip();
        }

        IOException error(String message) {
            return new IOException("Line " + line + ": " + message);
        }

        int integer(int index, String name) throws IOException {
            try {
                return Integer.parseInt(field(index));
            } catch (NumberFormatException e) {
                throw error("Invalid " + name);
            }
        }

        int nonnegative(int index, String name) throws IOException {
            int value = integer(index, name);
            if (value < 0) {
                throw error(name + " must be nonnegative");
            }
            return value;
        }

        double number(int index, String name, double maximum) throws IOException {
            try {
                double value = Double.parseDouble(field(index));
                if (!Double.isFinite(value) || value < 0 || value > maximum) {
                    throw error(name + " is out of range");
                }
                return value;
            } catch (NumberFormatException e) {
                throw error("Invalid " + name);
            }
        }

        boolean flag(int index, String name) throws IOException {
            return switch (field(index)) {
                case "true" -> true;
                case "false" -> false;
                default -> throw error("Invalid " + name);
            };
        }

        <T> T reference(Map<Integer, T> objects, int index, String name) throws IOException {
            T value = objects.get(nonnegative(index, name));
            if (value == null) {
                throw error("Unknown " + name + " " + field(index));
            }
            return value;
        }
    }

    private AirMap() {}

    static void write(Path path, SavedGame saved) throws IOException {
        Path target = path.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), ".airmap-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary)) {
                writeRound(writer, saved);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void writeRound(BufferedWriter writer, SavedGame saved) throws IOException {
        GameState.Snapshot game = saved.state();
        writeRow(writer, game.elapsed());
        writeRow(writer, "STATE", 1, game.completedJourneys(), game.freePlanes(), game.spawnTimer(),
                saved.nextRouteColor());

        Map<Airport, Integer> airportIds = new LinkedHashMap<>();
        for (Airport airport : game.airports()) {
            int id = airportIds.size();
            airportIds.put(airport, id);
            writeRow(writer, "AIRPORT", id, airport.center().getX(), airport.center().getY());
        }
        for (AirportSpec spec : game.pending()) {
            writeRow(writer, "PENDING", spec.normX(), spec.normY(), spec.opensAtSeconds());
        }

        Map<Route, RouteStatus> allRoutes = new LinkedHashMap<>();
        game.routes().forEach(route -> allRoutes.put(route, RouteStatus.ACTIVE));
        game.retiringRoutes().forEach(route -> allRoutes.put(route, RouteStatus.RETIRING));
        for (Airplane plane : game.airplanes()) {
            allRoutes.putIfAbsent(plane.flight().route(), RouteStatus.DETACHED);
        }
        Map<Route, Integer> routeIds = new LinkedHashMap<>();
        for (var entry : allRoutes.entrySet()) {
            Route route = entry.getKey();
            int id = routeIds.size();
            routeIds.put(route, id);
            writeRow(writer, "ROUTE", id, entry.getValue(), route.isLoop(),
                    route.getColor().getRGB() & 0xffffff);
            for (int i = 0; i < route.numLegs(); i++) {
                writeRow(writer, "LEG", airportIds.get(route.get(i)),
                        airportIds.get(route.get((i + 1) % route.numStops())), id, i);
            }
        }

        for (int id = 0; id < game.airplanes().size(); id++) {
            Airplane plane = game.airplanes().get(id);
            Airplane.Flight flight = plane.flight();
            int destination =
                    flight.destination() == null ? -1 : airportIds.get(flight.destination());
            writeRow(writer, "PLANE", id, airportIds.get(flight.lastAirport()), destination,
                    flight.direction(), routeIds.get(flight.route()), flight.speed(),
                    flight.distance(), flight.waitSeconds(), flight.recalled());
            writePassengers(writer, "PLANE", id, plane.onboardPassengers(), airportIds);
        }
        for (var entry : airportIds.entrySet()) {
            writePassengers(writer, "AIRPORT", entry.getValue(), entry.getKey().waitingPassengers(),
                    airportIds);
        }
    }

    private static void writePassengers(BufferedWriter writer, String owner, int id,
            List<Passenger> passengers, Map<Airport, Integer> airportIds) throws IOException {
        for (Passenger passenger : passengers) {
            StringJoiner row = new StringJoiner(",");
            row.add("PASSENGER").add(owner).add(Integer.toString(id));
            row.add(airportIds.get(passenger.getDestination()).toString());
            for (Airport stop : passenger.remainingStops()) {
                row.add(airportIds.get(stop).toString());
            }
            writer.write(row.toString());
            writer.newLine();
        }
    }

    private static void writeRow(BufferedWriter writer, Object... fields) throws IOException {
        StringJoiner row = new StringJoiner(",");
        for (Object field : fields) {
            row.add(field.toString());
        }
        writer.write(row.toString());
        writer.newLine();
    }

    static SavedGame read(Path path) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String first = reader.readLine();
            if (first == null) {
                throw new IOException("Line 1: Missing elapsed time");
            }
            double elapsed =
                    new Row(1, new String[] {first}).number(0, "elapsed time", Double.MAX_VALUE);
            Map<String, List<Row>> rows = readRows(reader);
            return restoreRound(elapsed, rows);
        }
    }

    private static Map<String, List<Row>> readRows(BufferedReader reader) throws IOException {
        Map<String, List<Row>> rows = new LinkedHashMap<>();
        String line;
        int lineNumber = 1;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            if (line.isBlank()) {
                continue;
            }
            Row row = new Row(lineNumber, line.split(",", -1));
            String type = row.field(0);
            int expected = switch (type) {
                case "STATE" -> 6;
                case "AIRPORT", "PENDING" -> 4;
                case "ROUTE", "LEG" -> 5;
                case "PLANE" -> 10;
                case "PASSENGER" -> -1;
                default -> throw row.error("Unknown record type " + type);
            };
            if (expected < 0 ? row.fields().length < 4 : row.fields().length != expected) {
                throw row.error("Wrong number of fields for " + type);
            }
            rows.computeIfAbsent(type, key -> new ArrayList<>()).add(row);
        }
        return rows;
    }

    private static SavedGame restoreRound(double elapsed, Map<String, List<Row>> rows)
            throws IOException {
        List<Row> headers = rows.getOrDefault("STATE", List.of());
        if (headers.isEmpty()) {
            throw new IOException("Line 2: Missing STATE record");
        }
        if (headers.size() > 1) {
            throw headers.get(1).error("Duplicate STATE record");
        }
        Row state = headers.get(0);
        if (state.integer(1, "version") != 1) {
            throw state.error("Unsupported save version");
        }
        int score = state.nonnegative(2, "score");
        int freePlanes = state.nonnegative(3, "free planes");
        double spawnTimer =
                state.number(4, "spawn timer", Math.nextDown(GameState.INITIAL_SPAWN_INTERVAL));
        int nextColor = state.nonnegative(5, "next route color");

        Map<Integer, Airport> airports = new TreeMap<>();
        for (var entry : indexedRows(rows, "AIRPORT").entrySet()) {
            Row row = entry.getValue();
            airports.put(entry.getKey(),
                    new Airport(row.number(2, "airport x", GameState.MAP_WIDTH),
                            row.number(3, "airport y", GameState.MAP_HEIGHT)));
        }
        List<AirportSpec> pending = new ArrayList<>();
        double previousOpening = elapsed;
        for (Row row : rows.getOrDefault("PENDING", List.of())) {
            int opening = row.nonnegative(3, "opening time");
            if (opening <= elapsed || opening < previousOpening) {
                throw row.error(
                        "Pending airports must be in opening order and open after the saved time");
            }
            pending.add(new AirportSpec(
                    row.number(1, "normalized x", 1), row.number(2, "normalized y", 1), opening));
            previousOpening = opening;
        }

        Map<Integer, Row> routeRows = indexedRows(rows, "ROUTE");
        Map<Integer, Map<Integer, Row>> legsByRoute = new LinkedHashMap<>();
        for (Row row : rows.getOrDefault("LEG", List.of())) {
            row.reference(routeRows, 3, "route ID");
            int routeId = row.integer(3, "route ID");
            Map<Integer, Row> legs = legsByRoute.computeIfAbsent(routeId, key -> new TreeMap<>());
            if (legs.putIfAbsent(row.nonnegative(4, "leg index"), row) != null) {
                throw row.error("Duplicate leg index");
            }
        }
        Map<Integer, Route> routes = new TreeMap<>();
        List<Route> active = new ArrayList<>();
        List<Route> retiring = new ArrayList<>();
        for (var entry : routeRows.entrySet()) {
            Row row = entry.getValue();
            Route route =
                    restoreRoute(row, legsByRoute.getOrDefault(entry.getKey(), Map.of()), airports);
            routes.put(entry.getKey(), route);
            switch (row.field(2)) {
                case "ACTIVE" -> active.add(route);
                case "RETIRING" -> retiring.add(route);
                case "DETACHED" -> {
                }
                default -> throw row.error("Invalid route status");
            }
        }

        Map<Integer, Row> planeRows = indexedRows(rows, "PLANE");
        Map<Row, List<Passenger>> onboard = new LinkedHashMap<>();
        for (Row row : rows.getOrDefault("PASSENGER", List.of())) {
            restorePassenger(row, airports, planeRows, onboard);
        }
        List<Airplane> planes = new ArrayList<>();
        for (Row row : planeRows.values()) {
            planes.add(restorePlane(row, airports, routes, onboard.getOrDefault(row, List.of())));
        }

        GameState.Snapshot game = new GameState.Snapshot(List.copyOf(airports.values()),
                List.copyOf(planes), List.copyOf(active), List.copyOf(retiring),
                List.copyOf(pending), freePlanes, score, elapsed, spawnTimer);
        return new SavedGame(game, nextColor);
    }

    private static Map<Integer, Row> indexedRows(Map<String, List<Row>> rows, String type)
            throws IOException {
        Map<Integer, Row> indexed = new TreeMap<>();
        for (Row row : rows.getOrDefault(type, List.of())) {
            if (indexed.putIfAbsent(row.nonnegative(1, type + " ID"), row) != null) {
                throw row.error("Duplicate " + type + " ID");
            }
        }
        return indexed;
    }

    private static Route restoreRoute(
            Row row, Map<Integer, Row> legs, Map<Integer, Airport> airports) throws IOException {
        boolean loop = row.flag(3, "loop flag");
        int color = row.nonnegative(4, "route color");
        if (color > 0xffffff) {
            throw row.error("Route color is out of range");
        }
        if (legs.isEmpty()) {
            throw row.error("Route is missing legs");
        }

        List<Airport> stops = new ArrayList<>();
        for (int index = 0; index < legs.size(); index++) {
            Row leg = legs.get(index);
            if (leg == null) {
                throw row.error("Route is missing leg " + index);
            }
            Airport from = leg.reference(airports, 1, "start airport");
            Airport to = leg.reference(airports, 2, "end airport");
            if (index == 0) {
                stops.add(from);
            }
            if (stops.get(stops.size() - 1) != from) {
                throw leg.error("Leg does not start where the previous leg ends");
            }
            stops.add(to);
        }
        if (loop && stops.remove(stops.size() - 1) != stops.get(0)) {
            throw row.error("Route loop does not close");
        }
        try {
            Route route = new Route(stops, new Color(color));
            if (loop && !route.closeLoop()) {
                throw row.error("A loop needs at least three stops");
            }
            return route;
        } catch (IllegalArgumentException e) {
            throw row.error(e.getMessage());
        }
    }

    private static void restorePassenger(Row row, Map<Integer, Airport> airports,
            Map<Integer, Row> planeRows, Map<Row, List<Passenger>> onboard) throws IOException {
        Passenger passenger = new Passenger(row.reference(airports, 3, "destination airport"));
        List<Airport> remaining = new ArrayList<>();
        for (int i = 4; i < row.fields().length; i++) {
            remaining.add(row.reference(airports, i, "itinerary airport"));
        }
        passenger.setItinerary(remaining);
        switch (row.field(1)) {
            case "AIRPORT" ->
                row.reference(airports, 2, "owner airport").enqueuePassenger(passenger);
            case "PLANE" -> {
                Row plane = row.reference(planeRows, 2, "owner plane");
                List<Passenger> passengers =
                        onboard.computeIfAbsent(plane, key -> new ArrayList<>());
                if (passengers.size() >= Airplane.CAPACITY) {
                    throw row.error("Plane exceeds its capacity");
                }
                passengers.add(passenger);
            }
            default -> throw row.error("Invalid passenger owner type");
        }
    }

    private static Airplane restorePlane(Row row, Map<Integer, Airport> airports,
            Map<Integer, Route> routes, List<Passenger> passengers) throws IOException {
        Airport last = row.reference(airports, 2, "last airport");
        Airport destination = row.integer(3, "destination airport") == -1
                ? null
                : row.reference(airports, 3, "destination airport");
        int direction = row.integer(4, "flight direction");
        if (direction != 1 && direction != -1) {
            throw row.error("Flight direction must be 1 or -1");
        }
        Route route = row.reference(routes, 5, "route ID");
        double speed = row.number(6, "speed", Double.MAX_VALUE);
        if (speed == 0) {
            throw row.error("Plane speed must be positive");
        }
        double distance = row.number(7, "distance",
                destination == null ? 0 : last.center().distance(destination.center()));
        double wait = row.number(8, "ground wait", destination == null ? Double.MAX_VALUE : 0);
        if (destination == null && !passengers.isEmpty()) {
            throw row.error("A grounded plane cannot have passengers");
        }
        return Airplane.restore(new Airplane.Flight(route, last, destination, direction, speed,
                                        distance, wait, row.flag(9, "recall flag")),
                passengers);
    }
}
