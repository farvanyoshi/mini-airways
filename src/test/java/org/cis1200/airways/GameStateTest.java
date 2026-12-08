package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.util.List;

import org.junit.jupiter.api.Test;

public class GameStateTest {
    private static final AirportSpec A = new AirportSpec(0.25, 0.5, 0);
    private static final AirportSpec B = new AirportSpec(0.5, 0.5, 0);
    private static final AirportSpec C = new AirportSpec(0.75, 0.5, 0);
    private static final MapDefinition TEST_MAP = new MapDefinition(List.of(A, B, C));

    @Test
    public void testFleetGrowsAtMinuteMarksAndStopsAtSix() {
        GameState game = new GameState();
        game.startNewGame(new MapDefinition(List.of(A)));
        game.advance(59.75);
        assertEquals(2, game.getFreePlanes());
        game.advance(0.25);
        assertEquals(3, game.getFreePlanes());

        game = GameState.restore(game.snapshot());
        game.advance(180);
        assertEquals(6, game.getFreePlanes());
        game.advance(120);
        assertEquals(6, game.getFreePlanes());
    }

    @Test
    public void testPassengerSpawning() {
        double[] elapsedTimes = {0, 60, 360, 720};
        double[] intervals = {3, 2.75, 1.5, 1.5};
        for (int i = 0; i < elapsedTimes.length; i++) {
            // Start with an empty queue at each phase of the round.
            GameState game = new GameState();
            game.startNewGame(TEST_MAP);
            GameState.Snapshot start = game.snapshot();
            game = GameState.restore(new GameState.Snapshot(start.airports(), List.of(), List.of(),
                    List.of(), List.of(), start.freePlanes(), 0, elapsedTimes[i], 0));
            game.advance(intervals[i] - 0.25);
            for (Airport origin : game.airports()) {
                assertTrue(origin.waitingPassengers().isEmpty());
            }
            game.advance(0.25);
            int count = 0;
            for (Airport origin : game.airports()) {
                for (Passenger passenger : origin.waitingPassengers()) {
                    assertNotSame(origin, passenger.getDestination());
                    count++;
                }
            }
            assertTrue(count >= 1 && count <= 3);
        }
    }

    @Test
    public void testRebuildAndReplanOnRouteChange() {
        GameState game = new GameState();
        game.startNewGame(TEST_MAP);
        Airport a = game.airports().get(0);
        Airport b = game.airports().get(1);
        Airport c = game.airports().get(2);
        Passenger passenger = game.addPassenger(a, c);
        assertNull(passenger.nextStop());

        Route connecting = new Route(List.of(a, b));
        game.addRoute(connecting);
        game.extendRoute(connecting, Route.Endpoint.END, c);
        assertEquals(List.of(b, c), passenger.remainingStops());
        assertSame(game.findItinerary(a, c), game.findItinerary(a, c));

        Route direct = new Route(List.of(a, c));
        game.addRoute(direct);
        Passenger directPassenger = game.addPassenger(a, c);
        assertEquals(List.of(c), directPassenger.remainingStops());
        assertEquals(List.of(b, c), passenger.remainingStops());

        assertTrue(game.removeStop(direct, a));
        assertEquals(List.of(b, c), directPassenger.remainingStops());
        assertEquals(List.of(b, c), game.findItinerary(a, c));
    }

    @Test
    public void testLoopsKeepDirection() {
        GameState game = new GameState();
        game.startNewGame(TEST_MAP);
        Airport a = game.airports().get(0);
        Airport b = game.airports().get(1);
        Airport c = game.airports().get(2);
        Route route = new Route(List.of(a, b, c));
        game.addRoute(route);
        assertEquals(List.of(b, a), game.findItinerary(c, a));

        game.extendRoute(route, Route.Endpoint.END, a);
        assertEquals(List.of(a), game.findItinerary(c, a));
        assertEquals(List.of(b, c), game.findItinerary(a, c));
    }

    @Test
    public void testSharedLegsSeparateBothDirectionsAndKeepPlanesOnTheirLanes() {
        GameState game = new GameState();
        game.startNewGame(TEST_MAP);
        Airport a = game.airports().get(0);
        Airport b = game.airports().get(1);
        Airport c = game.airports().get(2);
        Route forward = new Route(List.of(a, b));
        game.addRoute(forward);
        game.advance(0);
        game.advance(0.5);
        Airplane first = game.airplanes().get(0);

        // Extending the route rebuilds its legs while this flight keeps its original leg.
        game.extendRoute(forward, Route.Endpoint.END, c);
        Route reverse = new Route(List.of(b, a));
        game.addRoute(reverse);
        Point2D upperLane = new Point2D.Double(600, 444);
        Point2D lowerLane = new Point2D.Double(600, 456);
        assertTrue(forward.contains(upperLane));
        assertFalse(forward.contains(lowerLane));
        assertTrue(reverse.contains(lowerLane));
        assertFalse(reverse.contains(upperLane));
        assertEquals(
                444, forward.getExtension(Route.Endpoint.START).getBounds2D().getCenterY(), 1e-6);
        assertEquals(
                456, reverse.getExtension(Route.Endpoint.END).getBounds2D().getCenterY(), 1e-6);

        game.advance(0);
        game.advance(0.5);
        assertEquals(200, first.flight().distance(), 1e-6);
        assertTrue(first.contains(new Point2D.Double(622, 444)));
        assertFalse(first.contains(new Point2D.Double(622, 456)));
        assertTrue(game.airplanes()
                        .get(game.airplanes().size() - 1)
                        .contains(new Point2D.Double(678, 456)));

        assertTrue(game.removeStop(reverse, a));
        assertFalse(forward.contains(lowerLane));
        game.advance(1.5);
        assertTrue(forward.contains(new Point2D.Double(600, 450)));
        assertEquals(450, forward.legAt(0).getDrawPosition(200).getY(), 1e-6);
    }

    @Test
    public void testAirportsOpenOnTime() {
        GameState game = new GameState();
        AirportSpec later = new AirportSpec(0.75, 0.5, 2);
        game.startNewGame(new MapDefinition(List.of(A, later)));

        assertEquals(1, game.airports().size());
        game.advance(1.75);
        assertEquals(1, game.airports().size());
        game.advance(0.25);
        assertEquals(2, game.airports().size());
        game.advance(0.25);
        assertEquals(2, game.airports().size());
    }

    @Test
    public void testGameOver() {
        GameState game = new GameState();
        AirportSpec later = new AirportSpec(0.75, 0.5, 2);
        MapDefinition map = new MapDefinition(List.of(A, B, later));
        game.startNewGame(map);
        Airport a = game.airports().get(0);
        Airport b = game.airports().get(1);
        for (int i = 0; i < Airport.CAPACITY; i++) {
            game.addPassenger(a, b);
        }
        game.advance(0);
        assertFalse(game.isGameOver());

        game.addPassenger(a, b);
        game.advance(0);
        assertTrue(game.isGameOver());
        game.advance(2);
        assertEquals(2, game.airports().size());

        game.startNewGame(map);
        assertFalse(game.isGameOver());
        assertTrue(game.airports().get(0).waitingPassengers().isEmpty());
        game.advance(2);
        assertEquals(3, game.airports().size());
    }
}
