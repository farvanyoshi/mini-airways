package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class AirMapTest {
    @Test
    public void testRoundTripResumesARecalledPlaneOnARemovedLeg(
            @TempDir Path directory) throws IOException {
        Airport a = new Airport(200, 450);
        Airport b = new Airport(400, 450);
        Airport c = new Airport(600, 450);
        Airport d = new Airport(800, 450);
        Route route = new Route(List.of(a, c, d), new Color(33, 97, 125));
        a.enqueuePassenger(passenger(d, c, d));
        a.enqueuePassenger(passenger(b));
        Airplane flying = Airplane.restore(new Airplane.Flight(route, c, b, -1, 200, 120, 0, true),
                List.of(passenger(b, b), passenger(d, b, d)));
        Airplane parked = Airplane.restore(
                new Airplane.Flight(route, a, null, 1, 200, 0, 0.75, false), List.of());
        GameState game = GameState.restore(
                new GameState.Snapshot(List.of(a, b, c, d), List.of(flying, parked), List.of(route),
                        List.of(), List.of(new AirportSpec(0.9, 0.65, 9)), 0, 7, 8, 2.25));

        Path save = directory.resolve("round.airmap");
        AirMap.write(save, new AirMap.SavedGame(game.snapshot(), 4));
        AirMap.SavedGame loaded = AirMap.read(save);
        GameState restored = GameState.restore(loaded.state());
        Airport restoredB = restored.airports().get(1);
        Airport restoredD = restored.airports().get(3);
        Airplane restoredFlight = restored.airplanes().get(0);

        assertEquals(4, loaded.nextRouteColor());
        assertEquals(7, restored.getCompletedJourneys());
        assertEquals(0, restored.getFreePlanes());
        assertEquals(-1, restoredFlight.getDirection());
        assertEquals(120, restoredFlight.flight().distance(), 1e-9);
        assertFalse(restoredFlight.flight().route().contains(restoredB));
        assertEquals(List.of(restoredB, restoredD),
                restoredFlight.onboardPassengers().get(1).remainingStops());
        assertEquals(List.of(restoredD, restoredB),
                restored.airports()
                        .get(0)
                        .waitingPassengers()
                        .stream()
                        .map(Passenger::getDestination)
                        .toList());
        assertEquals(0.75,
                restored.airplanes().get(restored.airplanes().size() - 1).flight().waitSeconds(),
                1e-9);

        Path secondSave = directory.resolve("second.airmap");
        AirMap.write(
                secondSave, new AirMap.SavedGame(restored.snapshot(), loaded.nextRouteColor()));
        assertEquals(Files.readString(save), Files.readString(secondSave));

        restored.advance(0.5);
        assertEquals(4, restored.airports().size());
        assertEquals(7, restored.getCompletedJourneys());
        assertEquals(2, waitingCount(restored));
        restored.advance(0.25);
        assertEquals(8, restored.getCompletedJourneys());
        assertTrue(waitingCount(restored) >= 4);
        assertSame(restoredB, restoredFlight.getLastAirport());
        assertEquals(0, restored.getFreePlanes());

        restored.advance(0.25);
        assertEquals(5, restored.airports().size());
        assertEquals(1, restored.getFreePlanes());
        restored.advance(0);
        assertEquals(1, restored.getFreePlanes());
        assertEquals(8, restored.getCompletedJourneys());
    }

    @Test
    public void testInvalidSaveReportsTheBrokenReferenceLine(
            @TempDir Path directory) throws IOException {
        Path save = directory.resolve("invalid.airmap");
        Files.writeString(save, """
            0
            STATE,1,0,2,0,0
            AIRPORT,0,200,450
            PASSENGER,AIRPORT,0,4
            """);

        IOException error = assertThrows(IOException.class, () -> AirMap.read(save));
        assertEquals("Line 4: Unknown destination airport 4", error.getMessage());
    }

    private Passenger passenger(Airport destination, Airport... remainingStops) {
        Passenger passenger = new Passenger(destination);
        passenger.setItinerary(List.of(remainingStops));
        return passenger;
    }

    private int waitingCount(GameState game) {
        return game.airports()
                .stream()
                .mapToInt(airport -> airport.waitingPassengers().size())
                .sum();
    }
}
