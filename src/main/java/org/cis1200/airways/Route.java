package org.cis1200.airways;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Route
 */
public class Route implements Drawable {

    // Used by Bezier curve drawing
    private static final double OFFSET = 300;

    // Using collection to allow for multi-stop routes
    private final List<Airport> stops;

    private List<QuadraticBezier> curves;

    public Route(List<Airport> stops) {
        this.stops = new ArrayList<>(stops);

        curves = new ArrayList<>();
        for (int i = 0; i < stops.size() - 1; i++) {
            curves.add(createLegCurve(stops.get(i), stops.get(i + 1)));
        }
    }

    public int numLegs() {
        return stops.size() - 1;
    }

    public int numStops() {
        return stops.size();
    }

    private QuadraticBezier createLegCurve(Airport start, Airport end) {
        double x1 = start.getCenterX();
        double y1 = start.getCenterY();
        double x2 = end.getCenterX();
        double y2 = end.getCenterY();

        double dx = x2 - x1;
        double dy = y2 - y1;

        double length = Math.hypot(dx, dy);

        // idk what to do here so imma throw an error
        if (length == 0) {
            throw new IllegalArgumentException(
                "A route cannot go to where it started."
            );
        }

        // I thought it would look nice to use bezier curves,
        // so that's what these are for.
        // control values are midpoints adjusted along a normalized
        // perpendicular vector by `OFFSET`
        double midpointX = (x1 + x2) / 2;
        double midpointY = (y1 + y2) / 2;
        double offsetX = -dy / length * OFFSET;
        double offsetY = dx / length * OFFSET;

        return new QuadraticBezier(
            new Point2D.Double(x1, y1),
            new Point2D.Double(midpointX + offsetX, midpointY + offsetY),
            new Point2D.Double(x2, y2)
        );
    }

    public double getLegLength(int legIndex) {
        return curves.get(legIndex).arcLength();
    }

    public double getLegDistance(int legIndex) {
        return curves.get(legIndex).distance();
    }

    public Point2D getPositionAtDistance(int legIndex, double distance) {
        QuadraticBezier curve = curves.get(legIndex);
        return curve.pointAt(curve.findT(distance));
    }

    // TODO: adjust stroke width
    @Override
    public void draw(Graphics2D g) {
        if (stops.size() == 1) {
            return;
        }
        for (QuadraticBezier curve : curves) {
            curve.draw(g);
        }
    }
}
