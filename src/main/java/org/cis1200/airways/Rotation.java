package org.cis1200.airways;

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

// i wish i could use a record :(
/**
 * Rotation
 * 
 * The flight path a specific airplane will take.
 */
public final class Rotation implements Drawable {
    // switch to true for curvy routes
    private static final boolean CURVED_ROUTES = false;

    // using collection to allow for multi-stop routes
    private final List<Airport> stops;
    private final List<Leg> legs;

    public Rotation(List<Airport> stops) {
        this(stops, CURVED_ROUTES);
    }

    Rotation(List<Airport> stops, boolean curved) {
        this.stops = List.copyOf(stops);
        
        if (stops.size() < 2) {
            throw new IllegalArgumentException("A route requires at least two stops.");
        }
        
        List<Leg> temp = new ArrayList<>();

        for (int i = 0; i < this.stops.size() - 1; i++) {
            Airport start = this.stops.get(i);
            Airport end = this.stops.get(i + 1);
            if (start.equals(end)) {
                throw new IllegalArgumentException("Consecutive stops must differ.");
            }

            // I can't decide whether i like the straight routes or the curved routes so i made it chooseable
            temp.add(curved ? new CurvedLeg(start, end) : new StraightLeg(start, end));
        }
        this.legs = List.copyOf(temp);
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
        for (Leg leg : legs) {
            leg.draw(g);
        }
    }
}
