package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.jupiter.api.Test;

public class AirwaysTest {

    @Test
    public void testStraightGetPosition() {
        Route route = new Route(List.of(
                new Airport(0, 0),
                new Airport(100, 100),
                new Airport(125, 200)
        ));

        double firstLegLength = route.getLegLength(0);
        double secondLegLength = route.getLegLength(1);

        assertEquals(
            new Point2D.Double(0, 0),
            route.getPosition(0, 0.0)
        );
        
        Point2D firstMidpoint = route.getPosition(
            0,
            firstLegLength / 2.0
        );
        assertEquals(50.0, firstMidpoint.getX(), 1e-6);
        assertEquals(50.0, firstMidpoint.getY(), 1e-6);
        
        assertEquals(
            new Point2D.Double(100, 100),
            route.getPosition(0, firstLegLength)
        );

        assertEquals(
            new Point2D.Double(100, 100),
            route.getPosition(1, 0.0)
        );

        Point2D secondMidpoint = route.getPosition(
            1,
            secondLegLength / 2.0
        );
        assertEquals(112.5, secondMidpoint.getX(), 1e-6);
        assertEquals(150.0, secondMidpoint.getY(), 1e-6);

        assertEquals(new Point2D.Double(125, 200), route.getPosition(1, secondLegLength));
    }

    @Test
    public void testStraightLegLength() {
        Route route = new Route(List.of(new Airport(10, 20), new Airport(70, 100)));

        assertEquals(100.0, route.getLegLength(0), 1e-6);
    }

    @Test
    public void testStraightPositionAtQuarterDistance() {
        Route route = new Route(List.of(new Airport(10, 20), new Airport(70, 100)));

        assertEquals(new Point2D.Double(25, 40), route.getPosition(0, 25.0));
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
    public void testAddingAndRemovingStopsRebuildsTheLegs() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 100);
        Airport c = new Airport(200, 0);
        Airport d = new Airport(300, 0);
        Route route = new Route(List.of(b, c));

        route.addFirst(a);
        route.addLast(d);
        assertEquals(3, route.numLegs());
        assertTrue(route.contains(new Point2D.Double(50, 50)));
        assertSame(b, route.getDeparture(a, 1).destination());

        route.remove(b);
        assertEquals(2, route.numLegs());
        assertFalse(route.contains(new Point2D.Double(50, 50)));
        assertTrue(route.contains(new Point2D.Double(50, 0)));
        assertSame(c, route.getDeparture(a, 1).destination());
        assertThrows(IllegalArgumentException.class, () -> route.addLast(a));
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
    public void testPlaneFinishesItsLegAfterDestinationIsRemoved() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 0);
        Airport c = new Airport(200, 0);
        Route route = new Route(List.of(a, b, c));
        Airplane plane = new Airplane(route, 100);
        plane.advance(0);
        plane.advance(0.5);

        route.remove(b);
        assertFalse(plane.canReturnToFleet());
        assertFalse(plane.grounded());
        plane.advance(0.5);

        assertTrue(plane.grounded());
        assertSame(b, plane.getLastAirport());
        assertTrue(plane.canReturnToFleet());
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

    @Test
    public void testAirportOverflowsOnlyAfterPassingItsCapacity() {
        Airport a = new Airport(0, 0);
        Airport b = new Airport(100, 0);
        for (int i = 0; i < Airport.CAPACITY; i++) {
            a.enqueuePassenger(new Passenger(b));
        }
        assertFalse(a.overflowed());

        a.enqueuePassenger(new Passenger(b));
        assertTrue(a.overflowed());
    }
}
