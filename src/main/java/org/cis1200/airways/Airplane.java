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
    // all the defaults
    private static final double DEFAULT_SPEED = 200;

    private static final double LENGTH = 20;
    private static final double WAIT_DURATION = 1.0;
    
    private final Route route;
    private final double speed;

    private Leg currentLeg;
    private Airport destination;
    
    private double distanceOnLeg = 0;
    private int direction;
    private double waitSeconds = 0;

    private Airport lastAirport;

    private boolean recallRequested;

    public Airplane(Route route, Airport start, double speed) {
        this.route = route;
        this.lastAirport = start;
        this.speed = speed;
        this.direction = 1;
    }

    public Airplane(Route route, Airport start) {
        this(route, start, DEFAULT_SPEED);
    }

    // only used for demo i think?
    public Airplane(Route route, double speed) {
        this(route, route.getFirst(), speed);
    }

    public Airplane(Route route) {
        this(route, route.getFirst(), DEFAULT_SPEED);
    }

    public void advance(double elapsed) {
        // slight delay to allow for passengers to board
        if (waitSeconds > 0) {
            waitSeconds = Math.max(0, waitSeconds - elapsed);
            return;
        }

        if (currentLeg == null) {
            doDeparture();
            return;
        }
        
        double length = currentLeg.length;
        distanceOnLeg += direction * elapsed * speed;

        boolean arrived = direction > 0 ? distanceOnLeg >= length : distanceOnLeg <= 0;

        if (arrived) doArrival(length);
    }

    private void doDeparture() {
        int lastAirportIndex = route.indexOf(lastAirport);
        if (lastAirportIndex == -1) return;

        Departure nextDeparture = route.getDeparture(lastAirport, direction);

        currentLeg = nextDeparture.travelLeg();
        destination = nextDeparture.destination();
        direction = nextDeparture.direction();

        distanceOnLeg = direction == 1 ? 0 : currentLeg.length;
    }

    private void doArrival(double lastLegLength) {
        lastAirport = destination;
        currentLeg = null;
        destination = null;

        // locks plane to airport on arrival
        distanceOnLeg = direction > 0 ? lastLegLength : 0;
        waitSeconds = WAIT_DURATION;
    }

    public boolean onRoute(Route route) {
        return this.route == route;
    }

    public boolean recalled() {
        return recallRequested;
    }

    public void markForRemoval() {
        recallRequested = true;
    }

    public boolean grounded() {
        return currentLeg == null;
    }

    // TODO: do smth better than a square
    @Override
    public void draw(Graphics2D g) {
        if (grounded()) return;
        Point2D midpoint = currentLeg == null ? lastAirport.center() : currentLeg.getPosition(distanceOnLeg);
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
