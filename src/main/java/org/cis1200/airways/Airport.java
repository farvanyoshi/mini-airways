package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/**
 * Airport
 */
public record Airport(double x, double y) implements Drawable {
	private static final double RADIUS = 40;

	public Point2D center() {
        return new Point2D.Double(x, y);
    }

    public boolean contains(double inputX, double inputY) {
        // just computes euclidean distance;
        // simpler and cheaper than making a new shape
        double dx = inputX - x;
        double dy = inputY - y;
        return dx * dx + dy * dy <= RADIUS * RADIUS;
    }

	// TODO: allow for drawing variable shape and size airports
    @Override
    public void draw(Graphics2D g) {
        Ellipse2D.Double circle = new Ellipse2D.Double(
            x - RADIUS, y - RADIUS,
            2 * RADIUS, 2 * RADIUS
        );

        // This is to draw a darker circle with a light fill color,
        // then make sure that graphics context is unchanged.
        // just felt like doing ts
        Stroke oldStroke = g.getStroke();
        Color oldColor = g.getColor();
        try {
            g.setColor(new Color(220, 235, 250));
            g.fill(circle);

            g.setColor(new Color(35, 55, 75));
            g.setStroke(new BasicStroke(3f));
            g.draw(circle);
        } finally {
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }
    }
}