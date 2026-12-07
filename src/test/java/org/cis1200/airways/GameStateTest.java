package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

public class GameStateTest {
    private static final AirportSpec A = new AirportSpec(0.25, 0.5, 0);
    private static final AirportSpec B = new AirportSpec(0.5, 0.5, 0);
    private static final AirportSpec C = new AirportSpec(0.75, 0.5, 0);
    private static final MapDefinition TEST_MAP = new MapDefinition(List.of(A, B, C));

    @Test
    public void testMapSortsAirportSpecs() {
        AirportSpec late = new AirportSpec(-0.5, 1.5, 4);
        List<AirportSpec> specs = new ArrayList<>(List.of(late, B, A));
        MapDefinition map = new MapDefinition(specs);

        assertEquals(0.0, late.normX());
        assertEquals(1.0, late.normY());
        assertEquals(List.of(B, A, late), map.airports());
        assertEquals(List.of(late, B, A), specs);
    }

    @Test
    public void testPassengerSpawning() {
        GameState game = new GameState();
        game.startNewGame(TEST_MAP);

        game.advance(2.75);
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
        assertTrue(count >= 2 && count <= 6);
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
        assertTrue(game.airports().getFirst().waitingPassengers().isEmpty());
        game.advance(2);
        assertEquals(3, game.airports().size());
    }
}
