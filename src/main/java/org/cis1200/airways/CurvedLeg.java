package org.cis1200.airways;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

class CurvedLeg implements RouteLeg {
    private static final double OFFSET = 300;

    private final QuadraticBezier curve;

    CurvedLeg(Airport start, Airport end) {
        double x1 = start.getCenterX();
        double y1 = start.getCenterY();
        double x2 = end.getCenterX();
        double y2 = end.getCenterY();

        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);

        // shifts the control point off the midpoint
        double midpointX = (x1 + x2) / 2;
        double midpointY = (y1 + y2) / 2;
        double offsetX = -dy / length * OFFSET;
        double offsetY = dx / length * OFFSET;

        curve = new QuadraticBezier(
            start.getCenter(),
            new Point2D.Double(midpointX + offsetX, midpointY + offsetY),
            end.getCenter()
        );
    }

    @Override
    public double getLength() {
        return curve.arcLength();
    }

    @Override
    public Point2D getPosition(double distance) {
        return curve.pointAt(curve.findT(distance));
    }

    @Override
    public void draw(Graphics2D g) {
        curve.draw(g);
    }
}
