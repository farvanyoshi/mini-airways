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
    private static final double WAIT_DURATION = 1.0;
    
    private final Rotation route;

    private int leg;
    private double distanceOnLeg;
    private int direction;
    private double speed;
    private double waitSeconds;

    public Airplane(Rotation route) {
        this.route = route;
        this.leg = 0;
        this.distanceOnLeg = 0;
        this.direction = 1;
        this.speed = 10;
        this.waitSeconds = 0;
    }

    public Airplane(Rotation route, double speed) {
        this.route = route;
        this.leg = 0;
        this.distanceOnLeg = 0;
        this.direction = 1;
        this.speed = speed;
    }

    public void advance(double elapsed) {
        // slight delay to allow for passengers to board
        if (waitSeconds > 0) {
            waitSeconds = Math.max(0, waitSeconds - elapsed);
            return;
        }
        
        double length = route.getLegLength(leg);
        distanceOnLeg += direction * elapsed * speed;

        boolean arrived = direction > 0 ? distanceOnLeg >= length : distanceOnLeg <= 0;

        if (!arrived) {
            return;
        }

        // locks plane to airport on arrival
        distanceOnLeg = direction > 0 ? length : 0;
        waitSeconds = WAIT_DURATION;

        int nextLeg = leg + direction;
        if (nextLeg < 0 || nextLeg >= route.numLegs()) {
            direction = -direction;
        } else {
            leg = nextLeg;
            distanceOnLeg = direction > 0 ? 0 : route.getLegLength(leg);
        }
    }

    // TODO: do smth better than a square
    @Override
    public void draw(Graphics2D g) {
        Point2D midpoint = route.getPosition(leg, distanceOnLeg);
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
