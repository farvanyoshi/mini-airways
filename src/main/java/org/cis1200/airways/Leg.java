package org.cis1200.airways;

import java.awt.*;
import java.awt.geom.*;

class Leg {
    static final float WIDTH = 8f;
    private static final double HIT_RADIUS = 6;
    private static final BasicStroke ROUTE_STROKE =
            new BasicStroke(WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke HIT_STROKE =
            new BasicStroke(2 * (float) HIT_RADIUS, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    private final Point2D start;
    private final Point2D end;
    private final double length;
    private final double laneTransition;
    private double laneOffset = Double.NaN;
    private double laneX;
    private double laneY;
    private Shape area;
    private Shape hitArea;

    Leg(Point2D start, Point2D end) {
        this.start = start;
        this.end = end;
        this.length = this.start.distance(this.end);
        laneTransition = Math.min(Airport.getRadius() / 2, length / 3);
        setLaneOffset(0);
    }

    Point2D start() {
        return start;
    }

    Point2D end() {
        return end;
    }

    double length() {
        return length;
    }

    void setLaneOffset(double offset) {
        if (length == 0) {
            offset = 0;
        }
        if (offset == laneOffset) {
            return;
        }
        laneOffset = offset;

        Shape centerline;
        if (offset == 0) {
            laneX = 0;
            laneY = 0;
            centerline = new Line2D.Double(start, end);
        } else {
            laneX = -(end.getY() - start.getY()) * offset / length;
            laneY = (end.getX() - start.getX()) * offset / length;
            Point2D first = getPosition(laneTransition);
            Point2D last = getPosition(length - laneTransition);

            // Bring the lane back to the airport center at either end.
            Path2D path = new Path2D.Double();
            path.moveTo(start.getX(), start.getY());
            path.lineTo(first.getX() + laneX, first.getY() + laneY);
            path.lineTo(last.getX() + laneX, last.getY() + laneY);
            path.lineTo(end.getX(), end.getY());
            centerline = path;
        }
        area = ROUTE_STROKE.createStrokedShape(centerline);
        hitArea = HIT_STROKE.createStrokedShape(centerline);
    }

    public Point2D getPosition(double distance) {
        double param = length == 0 ? 0 : Math.max(0, Math.min(1, distance / length));

        return new Point2D.Double(start.getX() + (end.getX() - start.getX()) * param,
                start.getY() + (end.getY() - start.getY()) * param);
    }

    Point2D getDrawPosition(double distance) {
        Point2D point = getPosition(distance);
        if (laneOffset == 0) {
            return point;
        }
        double fromEnd = Math.max(0, Math.min(distance, length - distance));
        double ratio = Math.min(1, fromEnd / laneTransition);
        point.setLocation(point.getX() + laneX * ratio, point.getY() + laneY * ratio);
        return point;
    }

    Point2D getLaneEndpoint(boolean atStart) {
        Point2D point = atStart ? start : end;
        return new Point2D.Double(point.getX() + laneX, point.getY() + laneY);
    }

    public Point2D getLengthComponents() {
        return new Point2D.Double(end.getX() - start.getX(), end.getY() - start.getY());
    }

    public boolean contains(Point2D point) {
        return hitArea.contains(point);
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
