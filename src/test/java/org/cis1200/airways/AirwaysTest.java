package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Point2D;
import java.util.List;

import org.junit.jupiter.api.Test;

public class AirwaysTest {

    @Test
    public void testGetPosition() {
        Rotation route = new Rotation(List.of(
                new Airport(0, 0),
                new Airport(100, 100),
                new Airport(125, 200)
        ), false);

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
        Rotation route = new Rotation(List.of(new Airport(10, 20), new Airport(70, 100)), false);

        assertEquals(100.0, route.getLegLength(0), 1e-6);
    }

    @Test
    public void testPositionAtQuarterDistance() {
        Rotation route = new Rotation(List.of(new Airport(10, 20), new Airport(70, 100)), false);

        assertEquals(new Point2D.Double(25, 40), route.getPosition(0, 25.0));
    }

    @Test
    public void testCurvedLeg() {
        Rotation route = new Rotation(List.of(new Airport(0, 0), new Airport(100, 0)), true);
        double length = route.getLegLength(0);

        assertTrue(length > 100.0);
        assertEquals(new Point2D.Double(0, 0), route.getPosition(0, 0));
        assertEquals(new Point2D.Double(100, 0), route.getPosition(0, length));

        Point2D midpoint = route.getPosition(0, length / 2.0);
        assertEquals(50.0, midpoint.getX(), 1e-6);
        assertEquals(150.0, midpoint.getY(), 1e-6);
    }
}
