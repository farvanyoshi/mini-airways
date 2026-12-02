package org.cis1200.airways;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

// TODO: make Route immutable, convert to record
/**
 * Route
 */
public class Route implements Drawable {
    // switch to true for curvy routes
    private static final boolean CURVED_ROUTES = false;

    // using collection to allow for multi-stop routes
    private final List<Airport> stops;
    private final List<RouteLeg> legs;

    public Route(List<Airport> stops) {
        this(stops, CURVED_ROUTES);
    }

    Route(List<Airport> stops, boolean curved) {
        this.stops = new ArrayList<>(stops);
        this.legs = new ArrayList<>();

        for (int i = 0; i < this.stops.size() - 1; i++) {
            Airport start = this.stops.get(i);
            Airport end = this.stops.get(i + 1);
            if (start.center().equals(end.center())) {
                throw new IllegalArgumentException("A route cannot go to where it started.");
            }

            legs.add(curved ? new CurvedLeg(start, end) : new StraightLeg(start, end));
        }
    }

    public int numLegs() {
        return legs.size();
    }

    public int numStops() {
        return stops.size();
    }

    public double getLegLength(int legIndex) {
        if (legIndex < 0 || legIndex >= numLegs()) {
            return 0;
        }

        return legs.get(legIndex).getLength();
    }

    public Point2D getPosition(int legIndex, double distance) {
        if (legIndex < 0 || legIndex >= numLegs()) {
            throw new IllegalArgumentException("Invalid leg index.");
        }

        return legs.get(legIndex).getPosition(distance);
    }

    // TODO: adjust stroke width
    @Override
    public void draw(Graphics2D g) {
        for (RouteLeg leg : legs) {
            leg.draw(g);
        }
    }
}
