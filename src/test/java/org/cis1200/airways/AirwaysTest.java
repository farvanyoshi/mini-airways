package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.util.List;

import org.junit.jupiter.api.Test;

public class AirwaysTest {

    @Test
    public void testStraightLegGeometry() {
        Route route = new Route(List.of(new Airport(10, 20), new Airport(70, 100)));

        assertEquals(100.0, route.getLegLength(0), 1e-6);
        Point2D quarter = route.getPosition(0, 25);
        assertEquals(25.0, quarter.getX(), 1e-6);
        assertEquals(40.0, quarter.getY(), 1e-6);
    }

    @Test
    public void testLoopUsesClosingLegInBothDirections() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 0);
        Airport c = new Airport(100, 100);
        Route route = new Route(List.of(a, b, c));

        assertTrue(route.closeLoop());
        assertFalse(route.closeLoop());
        assertEquals(3, route.numStops());
        assertEquals(3, route.numLegs());
        assertTrue(route.getExtension(Route.Endpoint.START).isEmpty());
        assertTrue(route.getExtension(Route.Endpoint.END).isEmpty());

        Departure forward = route.getDeparture(c, 1);
        Departure backward = route.getDeparture(a, -1);
        assertEquals(a, forward.destination());
        assertEquals(c, backward.destination());
        assertEquals(1, forward.direction());
        assertEquals(-1, backward.direction());
        assertSame(forward.travelLeg(), backward.travelLeg());
        assertEquals(c.center(), forward.travelLeg().getPosition(0));
        assertEquals(a.center(), forward.travelLeg().getPosition(route.getLegLength(2)));
    }

    @Test
    public void testTwoStopRouteStaysOpenAndReverses() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 0);
        Route route = new Route(List.of(a, b));

        assertFalse(route.closeLoop());
        assertEquals(1, route.numLegs());
        assertEquals(a, route.getDeparture(b, 1).destination());
        assertEquals(-1, route.getDeparture(b, 1).direction());
        assertEquals(b, route.getDeparture(a, -1).destination());
        assertEquals(1, route.getDeparture(a, -1).direction());
    }

    @Test
    public void testPlaneLeavesExtraPassengersBehind() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 0);
        Passenger extraPassenger = new Passenger(b);
        extraPassenger.setItinerary(List.of(b));
        for (int i = 0; i < Airplane.CAPACITY; i++) {
            Passenger passenger = new Passenger(b);
            passenger.setItinerary(List.of(b));
            a.enqueuePassenger(passenger);
        }
        a.enqueuePassenger(extraPassenger);

        Airplane plane = new Airplane(new Route(List.of(a, b)), 100);
        plane.advance(0);

        assertEquals(List.of(extraPassenger), a.waitingPassengers());
        assertEquals(Airplane.CAPACITY, plane.advance(1));
    }

    @Test
    public void testPassengerOnlyAdvancesAtTheExpectedStop() {
        Airport b = new Airport(100, 0);
        Airport c = new Airport(200, 0);
        Passenger passenger = new Passenger(c);
        passenger.setItinerary(List.of(b, c));

        passenger.recordArrival(c);
        assertEquals(List.of(b, c), passenger.remainingStops());
        passenger.recordArrival(b);
        assertEquals(List.of(c), passenger.remainingStops());
        passenger.setItinerary(List.of());
        assertNull(passenger.nextStop());
    }

}
