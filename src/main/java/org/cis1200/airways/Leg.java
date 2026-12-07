package org.cis1200.airways;

import java.awt.*;
import java.awt.geom.*;

class Leg implements Drawable {
    static final float WIDTH = 8f;
    private static final double HIT_RADIUS = 6;

    public final Point2D start;
    public final Point2D end;
    public final double length;
    private final Line2D line;
    private final Shape area;

    Leg(Point2D start, Point2D end) {
        this.start = start;
        this.end = end;
        this.length = this.start.distance(this.end);
        this.line = new Line2D.Double(this.start, this.end);
        this.area = new BasicStroke(WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(line);
    }

    public Point2D getPosition(double distance) {
        double param = Math.max(0, Math.min(1, distance / length));

        return new Point2D.Double(
            start.getX() + (end.getX() - start.getX()) * param,
            start.getY() + (end.getY() - start.getY()) * param
        );
    }

    public Point2D getLengthComponents() {
        return new Point2D.Double(end.getX() - start.getX(), end.getY() - start.getY());
    }

    public boolean contains(Point2D point) {
        return line.ptSegDistSq(point) <= HIT_RADIUS * HIT_RADIUS;
    }

    public void draw(Graphics2D g) {
        g.fill(area);
    }

    public void outline(Graphics2D g) {
        Stroke oldStroke = g.getStroke();
        try {
            g.setStroke(new BasicStroke(3f));
            g.draw(area);
        } finally {
            g.setStroke(oldStroke);
        }
    }
}
