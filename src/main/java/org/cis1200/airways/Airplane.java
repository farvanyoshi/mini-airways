package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/**
 * Airplane
 */
public class Airplane implements Drawable {
    private static final double LENGTH = 20;
    
    private final Route route;

    private int leg;
    private double distanceOnLeg;
    private int direction;
    private double speedMultiplier;

    public Airplane(Route route) {
        this.route = route;
        this.leg = 0;
        this.distanceOnLeg = 0;
        this.direction = 1;
        this.speedMultiplier = 1;
    }

    public Airplane(Route route, double speedMultiplier) {
        this.route = route;
        this.leg = 0;
        this.distanceOnLeg = 0;
        this.direction = 1;
        this.speedMultiplier = speedMultiplier;
    }

    public void advance(double amount) {
        distanceOnLeg += direction * amount * speedMultiplier;

        double length = route.getLegLength(leg);

        while (distanceOnLeg > length || distanceOnLeg < 0) {
            int nextLeg = leg + direction;
            if (nextLeg < 0 || nextLeg >= route.numLegs()) {
                distanceOnLeg = (1 + direction) * length - distanceOnLeg;
                direction = -direction;
            } else {
                double nextLength = route.getLegLength(nextLeg);
                distanceOnLeg += direction > 0 ? -length : nextLength;
                
                leg = nextLeg;
                length = nextLength;
            }
        }
    }

    // TODO: do smth better than a square
    @Override
    public void draw(Graphics2D g) {
        Point2D midpoint = route.getPositionAtDistance(leg, distanceOnLeg);
        Rectangle2D rect = new Rectangle2D.Double(
            midpoint.getX() - LENGTH, midpoint.getY() - LENGTH,
            2 * LENGTH, 2 * LENGTH
        );

        // This is to draw a darker circle with a light fill color,
        // then make sure that graphics context is unchanged.
        // just felt like doing ts
        Stroke oldStroke = g.getStroke();
        Color oldColor = g.getColor();
        try {
            g.setColor(new Color(220, 235, 250));
            g.fill(rect);

            g.setColor(new Color(35, 55, 75));
            g.setStroke(new BasicStroke(3f));
            g.draw(rect);
        } finally {
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }
    }
    
}
