package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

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

    private List<Passenger> passengers;

    private final int capacity = 120;

    public Airplane(Route route, Airport start, double speed) {
        this.route = route;
        this.lastAirport = start;
        this.speed = speed;
        this.direction = 1;
        this.passengers = new ArrayList<>();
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

    public int advance(double elapsed) {
        // slight delay to allow for passengers to board
        if (waitSeconds > 0) {
            waitSeconds = Math.max(0, waitSeconds - elapsed);
            return 0;
        }

        if (currentLeg == null) {
            doDeparture();
            return 0;
        }
        
        double length = currentLeg.length;
        distanceOnLeg += direction * elapsed * speed;

        boolean arrived = direction > 0 ? distanceOnLeg >= length : distanceOnLeg <= 0;

        return arrived ? doArrival(length) : 0;
    }

    private void doDeparture() {
        int lastAirportIndex = route.indexOf(lastAirport);
        if (lastAirportIndex == -1) return;

        Departure nextDeparture = route.getDeparture(lastAirport, direction);

        currentLeg = nextDeparture.travelLeg();
        destination = nextDeparture.destination();
        direction = nextDeparture.direction();

        distanceOnLeg = direction == 1 ? 0 : currentLeg.length;

        loadPassengers(destination);
    }

    private int doArrival(double lastLegLength) {
        lastAirport = destination;
        currentLeg = null;
        destination = null;
        
        // locks plane to airport on arrival
        distanceOnLeg = direction > 0 ? lastLegLength : 0;
        waitSeconds = WAIT_DURATION;
        return unloadPassengers();
    }

    private void loadPassengers(Airport destination) {
        // prepareDeparture will return a list of up to `capacity` passengers
        passengers.addAll(lastAirport.prepareDeparture(capacity - passengers.size(), destination));
    }

    private int unloadPassengers() {
        int delivered = lastAirport.receiveArrival(passengers);
        passengers.clear();
        return delivered;
    }

    public boolean onRoute(Route route) {
        return this.route == route;
    }

    public Route getRoute() {
        return new Route(this.route);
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
            g.setColor(Color.LIGHT_GRAY);
            g.fill(rect);

            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(3f));
            g.draw(rect);
        } finally {
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }

        drawPassengers(g, midpoint);
    }

    private void drawPassengers(Graphics2D g, Point2D planeCenter) {
        int count = passengers.size();
        double x = planeCenter.getX();
        double y = planeCenter.getY();

        if (count == 0) return;
        Graphics2D textGraphics = (Graphics2D) g.create();
        try {
            textGraphics.setFont(g.getFont().deriveFont(Font.BOLD, 16f));
            textGraphics.setColor(Color.BLACK);

            String text = Integer.toString(count);
            FontMetrics metrics = textGraphics.getFontMetrics();

            // who decided to make the point used for rendering completely arbitrary
            // for every single thing
            float leftEdge = (float) (x - metrics.stringWidth(text) / 2.0);
            float baseline = (float) (y + (metrics.getAscent() - metrics.getDescent()) / 2.0);

            textGraphics.drawString(text, leftEdge, baseline);
        } finally {
            textGraphics.dispose();
        }
    }

    public int getDirection() {
        return direction;
    }
    
    public boolean canReturnToFleet() {
        return grounded() && (recalled() || !route.contains(lastAirport));
    }

    public Airport getLastAirport() {
        return lastAirport;
    }
}
