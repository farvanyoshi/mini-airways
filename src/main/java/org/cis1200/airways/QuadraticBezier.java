package org.cis1200.airways;

import java.awt.*;
import java.awt.geom.*;
import java.util.Arrays;

public class QuadraticBezier implements Drawable {
    private final int LOOKUP_SAMPLES = 255;
    private final QuadCurve2D curve;

    // guaranteed to be sorted bc monotonically increasing always
    private final double[] lookup;

    public QuadraticBezier(Point2D start, Point2D control, Point2D end) {
        curve = new QuadCurve2D.Double(
            start.getX(), start.getY(),
            control.getX(), control.getY(),
            end.getX(), end.getY()
        );

        lookup = new double[LOOKUP_SAMPLES];

        Point2D last = pointAt(0);
        lookup[0] = 0;

        for (int i = 1; i < LOOKUP_SAMPLES; i++) {
            Point2D current = pointAt((double) i / (LOOKUP_SAMPLES - 1.0));
            lookup[i] = lookup[i - 1] + current.distance(last);
            last = current;
        }
    }

    public double findT(double s) {
        double total = lookup[LOOKUP_SAMPLES - 1];
        s = Math.max(0, Math.min(s, total));

        // linear interpolation based finder
        int upper = Arrays.binarySearch(lookup, s);
        if (upper >= 0) {
            return upper / (double) (LOOKUP_SAMPLES - 1.0);
        }
        upper = -upper - 1;
        int lower = upper - 1;

        double fractionBetween = (s - lookup[lower]) / (double) (lookup[upper] - lookup[lower]);
        return (lower + fractionBetween) / (double) (LOOKUP_SAMPLES - 1.0);
    }

    public Point2D pointAt(double t) {
        if (t < 0 || t > 1) {
            throw new IllegalArgumentException("t must be between 0 and 1.");
        }

        double xPosition =
            Math.pow((1 - t), 2) * curve.getX1()
            + 2 * (1 - t) * t * curve.getCtrlX()
            + Math.pow(t, 2) * curve.getX2();
        
        double yPosition =
            Math.pow((1 - t), 2) * curve.getY1()
            + 2 * (1 - t) * t * curve.getCtrlY()
            + Math.pow(t, 2) * curve.getY2();
        
        return new Point2D.Double(xPosition, yPosition);
    }

    public Point2D derivAt(double t) {
        if (t < 0 || t > 1) {
            throw new IllegalArgumentException("t must be between 0 and 1.");
        }

        double dx = 2 * ((1 - t) * (curve.getCtrlX() - curve.getX1())
                    + t * (curve.getX2() - curve.getCtrlX()));
        double dy = 2 * ((1 - t) * (curve.getCtrlY() - curve.getY1())
                    + t * (curve.getY2() - curve.getCtrlY()));

        return new Point2D.Double(dx, dy);
    }

    public double speedAt(double t) {
        Point2D deriv = derivAt(t);
        return Math.hypot(deriv.getX(), deriv.getY());
    }

    public double distance() {
        return curve.getP1().distance(curve.getP2());
    }

    public double arcLength() {
        return arcLength(1.0);
    }

    public double arcLength(double t) {
        if (t < 0 || t > 1) {
            throw new IllegalArgumentException("t must be between 0 and 1.");
        }

        if (t == 0.0) {
            return 0.0;
        }

        if (t == 1.0) {
            return lookup[LOOKUP_SAMPLES - 1];
        }

        double scaled = t * (LOOKUP_SAMPLES - 1);
        int index = (int) Math.floor(scaled);

        double fraction = scaled - index;
        return lookup[index] + fraction * (lookup[index + 1] - lookup[index]);
    }

    @Override
    public void draw(Graphics2D g) {
        Stroke oldStroke = g.getStroke();
        try {
            g.setStroke(new BasicStroke(3f));
            g.draw(curve);
        } finally {
            g.setStroke(oldStroke);
        }
    }
}
