package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.geom.Point2D;
import java.util.List;

import org.junit.jupiter.api.Test;

public class AirwaysTest {

    @Test
    public void testGetPosition() {
        Route route = new Route(List.of(
                new Airport(0, 0),
                new Airport(100, 100),
                new Airport(125, 200)
        ));

        double firstLegLength = route.getLegLength(0);
        double secondLegLength = route.getLegLength(1);


        assertEquals(
            new Point2D.Double(0, 0),
            route.getPositionAtDistance(0, 0.0)
        );
        
        Point2D firstMidpoint = route.getPositionAtDistance(
            0,
            firstLegLength / 2.0
        );
        assertEquals(46.4644661, firstMidpoint.getX(), 1e-6);
        assertEquals(53.5355339, firstMidpoint.getY(), 1e-6);
        
        assertEquals(
            new Point2D.Double(100, 100),
            route.getPositionAtDistance(0, firstLegLength)
        );



        assertEquals(
            new Point2D.Double(100, 100),
            route.getPositionAtDistance(1, 0.0)
        );

        Point2D secondMidpoint = route.getPositionAtDistance(
            1,
            secondLegLength / 2.0
        );
        assertEquals(107.6492875, secondMidpoint.getX(), 1e-6);
        assertEquals(151.2126781, secondMidpoint.getY(), 1e-6);

        assertEquals(new Point2D.Double(125, 200), route.getPositionAtDistance(1, secondLegLength));
    }

    @Test 
    public void testLegLongerThanDisplacement() {
        QuadraticBezier curve = new QuadraticBezier(
            new Point2D.Double(0, 0), 
            new Point2D.Double(75, 25), 
            new Point2D.Double(100, 100)
        );

        assert(curve.arcLength() >= Math.hypot(100, 100));
    }
    @Test
    public void testSAndTRoundTrip() {
        QuadraticBezier curve = new QuadraticBezier(
            new Point2D.Double(0, 0),
            new Point2D.Double(50, 50),
            new Point2D.Double(100, 100)
        );

        assertEquals(0.53, curve.findT(curve.arcLength(0.53)), 1e-6);
    }
}
