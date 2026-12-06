package org.cis1200.airways;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

// i wish i could use a record :(
/**
 * Route
 */
public final class Route implements Drawable {
    // switch to true for curvy routes, cuz i can't choose which to use
    private final Color color;
    private boolean loop;

    // using collection to allow for multi-stop routes
    private final List<Airport> stops;
    private final List<Leg> legs;

    Route(List<Airport> stops, Color color) {
        this.color = color;
        this.stops = new ArrayList<>(stops);
        if (stops.getFirst() == stops.getLast()) {
            loop = true;
            this.stops.removeLast();
        }
        
        if (stops.size() < 2) {
            throw new IllegalArgumentException("A route requires at least two stops.");
        }
        
        legs = new ArrayList<>();

        for (int i = 0; i < stops.size() - 1; i++) {
            Airport start = stops.get(i);
            Airport end = stops.get(i + 1);
            if (start.equals(end)) {
                throw new IllegalArgumentException("Consecutive stops must differ.");
            }

            // I can't decide whether i like the straight routes or the curved routes so i made it chooseable
            legs.add(makeLeg(start, end));
        }
    }

    Route(List<Airport> stops) {
        this(stops, Color.BLACK);
    }

    public boolean contains(Airport airport) {
        return stops.contains(airport);
    }

    public boolean contains(double inputX, double inputY) {
        for (Leg leg : legs) {
            if (leg.contains(inputX, inputY)) return true;
        }
        return false;
    }

    public Airport get(int index) {
        return stops.get(index);
    }

    public int indexOf(Airport airport) {
        return stops.indexOf(airport);
    }

    private Leg makeLeg(Airport start, Airport end) {
        return new Leg(start.center(), end.center());
    }

    public Departure getDeparture(Airport departure, int direction) {
        int currentStopIndex = stops.indexOf(departure);
		int nextStopIndex = stops.indexOf(departure) + direction;
        if (nextStopIndex < 0) {
            nextStopIndex = 1;
            direction = 1;
        } else if (nextStopIndex > numStops() - 1) {
            if (loop) {
                nextStopIndex = 0;
            }
            nextStopIndex = numStops() - 2;
            direction = -1;
        }

        return new Departure(
            legs.get(Math.min(nextStopIndex, currentStopIndex)),
            get(nextStopIndex),
            direction
        );
	}

    public void add(Airport airport, int index) {
        legs.remove(1);
        legs.add(makeLeg(stops.get(index), airport));
        legs.add(makeLeg(airport, stops.get(index)));
        stops.add(index, airport);
    }

    public void append(Airport airport) {
        if (airport == stops.getFirst()) {
            loop = true;
            return;
        }
        legs.add(makeLeg(stops.getLast(), airport));
        stops.add(airport);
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
        Color oldColor = g.getColor();
        try {
            g.setColor(color);
            for (Leg leg : legs) {
                leg.draw(g);
            }
        } finally {
            g.setColor(oldColor);
        }
    }

    public void drawSelected(Graphics2D g) {
        Color oldColor = g.getColor();
        try {
            g.setColor(Color.BLACK);
            for (Leg leg : legs) {
                leg.outline(g);
            }
        } finally {
            g.setColor(oldColor);
        }
        draw(g);
    }
}
