package org.cis1200.airways;

import java.awt.*;
import java.awt.geom.*;

class StraightLeg implements RouteLeg {
    private final Point2D start;
    private final Point2D end;
    private final double length;
    private final Line2D line;

    StraightLeg(Airport start, Airport end) {
        this.start = start.getCenter();
        this.end = end.getCenter();
        this.length = this.start.distance(this.end);
        this.line = new Line2D.Double(this.start, this.end);
    }

    @Override
    public double getLength() {
        return length;
    }

    @Override
    public Point2D getPosition(double distance) {
        double param = Math.max(0, Math.min(1, distance / length));

        return new Point2D.Double(
            start.getX() + (end.getX() - start.getX()) * param,
            start.getY() + (end.getY() - start.getY()) * param
        );
    }

    @Override
    public void draw(Graphics2D g) {
        Stroke oldStroke = g.getStroke();
        try {
            g.setStroke(new BasicStroke(3f));
            g.draw(line);
        } finally {
            g.setStroke(oldStroke);
        }
    }
}
