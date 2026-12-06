package org.cis1200.airways;

import java.awt.*;
import java.awt.geom.*;

class Leg {
    private final Point2D start;
    private final Point2D end;
    private final double length;
    private final Line2D line;
    private final Shape area;

    Leg(Point2D start, Point2D end) {
        this.start = start;
        this.end = end;
        this.length = this.start.distance(this.end);
        this.line = new Line2D.Double(this.start, this.end);
        this.area = new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(line);
    }

    public double getLength() {
        return length;
    }

    public Point2D getPosition(double distance) {
        double param = Math.max(0, Math.min(1, distance / length));

        return new Point2D.Double(
            start.getX() + (end.getX() - start.getX()) * param,
            start.getY() + (end.getY() - start.getY()) * param
        );
    }

    public boolean contains(double inputX, double inputY) {
        return area.contains(inputX, inputY);
    }

    public void draw(Graphics2D g) {
        g.fill(area);
    }

    public void outline(Graphics2D g) {
        Stroke oldStroke = g.getStroke();
        try {
            g.setStroke(new BasicStroke(4f));
            g.draw(area);
        } finally {
            g.setStroke(oldStroke);
        }
    }
}
