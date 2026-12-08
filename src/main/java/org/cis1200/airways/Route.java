package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;

// i wish i could use a record :(
/**
 * Route
 */
public final class Route implements Iterable<Airport> {
    enum Endpoint { START, END }

    private static final int EXTENSION_STEM_LENGTH = 38;
    private static final int EXTENSION_BAR_LENGTH = 28;

    private static final int EXTENSION_BAR_HALF_LENGTH = EXTENSION_BAR_LENGTH / 2;

    private final Color color;
    private boolean loop;

    // using collection to allow for multi-stop routes
    private final List<Airport> stops;
    private final List<Leg> legs;

    Route(List<Airport> stops, Color color) {
        this.color = color;
        if (stops.size() < 2) {
            throw new IllegalArgumentException("A route requires at least two stops.");
        }
        if (new HashSet<>(stops).size() != stops.size()) {
            throw new IllegalArgumentException("Each airport can appear only once on a route.");
        }

        this.stops = new ArrayList<>(stops);
        legs = new ArrayList<>();

        buildLegs();
    }

    Route(List<Airport> stops) {
        this(stops, Color.BLACK);
    }

    Route(Route route) {
        this(route.stops, route.color);
    }

    public boolean contains(Airport airport) {
        return stops.contains(airport);
    }

    public Color getColor() {
        return color;
    }

    public boolean contains(Point2D point) {
        // i love streams
        return legs.stream().anyMatch(leg -> leg.contains(point));
    }

    public Airport get(int index) {
        return stops.get(index);
    }

    public Airport getFirst() {
        return stops.get(0);
    }

    public Airport getLast() {
        return stops.get(stops.size() - 1);
    }

    public int indexOf(Airport airport) {
        return stops.indexOf(airport);
    }

    private Leg makeLeg(Airport start, Airport end) {
        return new Leg(start.center(), end.center());
    }

    public Departure getDeparture(Airport departure, int direction) {
        int currentStopIndex = stops.indexOf(departure);
        if (currentStopIndex < 0) {
            throw new IllegalArgumentException("Airport not in route");
        }

        int nextStopIndex = currentStopIndex + direction;
        if (nextStopIndex < 0 || nextStopIndex >= numStops()) {
            if (loop) {
                // can't use modulo operator bc eg. -1 % 3 = -1, which is not valid index
                // but that can happen if the plane is going backwards from first airport
                // floorMod gives 2 instead, which is accurate
                Airport nextStop = get(Math.floorMod(nextStopIndex, numStops()));
                return new Departure(legs.get(legs.size() - 1), nextStop, direction);
            }
            direction = -direction;
            nextStopIndex = currentStopIndex + direction;
        }

        return new Departure(
                legs.get(Math.min(nextStopIndex, currentStopIndex)), get(nextStopIndex), direction);
    }

    private void buildLegs() {
        legs.clear();
        for (int i = 0; i < numStops() - 1; i++) {
            legs.add(makeLeg(stops.get(i), stops.get(i + 1)));
        }

        if (loop) {
            legs.add(makeLeg(stops.get(stops.size() - 1), stops.get(0)));
        }
    }

    public void add(Airport airport, int index) {
        checkNewStop(airport);
        stops.add(index, airport);
        buildLegs();
    }

    public void addFirst(Airport airport) {
        checkNewStop(airport);
        stops.add(0, airport);
        buildLegs();
    }

    public void addLast(Airport airport) {
        checkNewStop(airport);
        stops.add(airport);
        buildLegs();
    }

    public void remove(Airport airport) {
        stops.remove(airport);
        if (numStops() < 3) {
            loop = false;
        }
        buildLegs();
    }

    public boolean closeLoop() {
        if (loop || numStops() < 3) {
            return false;
        }
        loop = true;
        buildLegs();
        return true;
    }

    private void checkNewStop(Airport airport) {
        if (loop) {
            throw new IllegalStateException("A closed route cannot be extended.");
        }
        if (contains(airport)) {
            throw new IllegalArgumentException("Each airport can appear only once on a route.");
        }
    }

    public int numLegs() {
        return legs.size();
    }

    Leg legAt(int index) {
        return legs.get(index);
    }

    public int numStops() {
        return stops.size();
    }

    public double getLegLength(int legIndex) {
        if (legIndex < 0 || legIndex >= numLegs()) {
            return 0;
        }

        return legs.get(legIndex).length();
    }

    public Point2D getPosition(int legIndex, double distance) {
        if (legIndex < 0 || legIndex >= numLegs()) {
            throw new IllegalArgumentException("Invalid leg index.");
        }

        return legs.get(legIndex).getPosition(distance);
    }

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
        drawSelected(g, Color.BLACK);
    }

    void drawSelected(Graphics2D g, Color outlineColor) {
        Color oldColor = g.getColor();
        try {
            g.setColor(outlineColor);
            for (Leg leg : legs) {
                leg.outline(g);
            }
        } finally {
            g.setColor(oldColor);
        }
        draw(g);
    }

    // apparently no access modifier mean accessible in package, but not outside?
    Area getExtension(Endpoint endpoint) {
        if (loop) {
            return new Area();
        }
        boolean isStart = endpoint == Endpoint.START;
        Leg leg = isStart ? legs.get(0) : legs.get(legs.size() - 1);

        // using this instead of null so i don't have to check it
        if (leg.length() == 0) {
            return new Area();
        }

        Point2D start = leg.getLaneEndpoint(true);
        Point2D end = leg.getLaneEndpoint(false);

        Point2D outer = isStart ? start : end;
        Point2D inner = isStart ? end : start;

        // direction vectors
        double ux = (outer.getX() - inner.getX()) / leg.length();
        double uy = (outer.getY() - inner.getY()) / leg.length();

        double tipX = outer.getX() + EXTENSION_STEM_LENGTH * ux;
        double tipY = outer.getY() + EXTENSION_STEM_LENGTH * uy;

        Point2D airport = isStart ? leg.start() : leg.end();
        Line2D stem = new Line2D.Double(airport.getX(), airport.getY(), tipX, tipY);
        Line2D bar = new Line2D.Double(tipX - EXTENSION_BAR_HALF_LENGTH * uy,
                tipY + EXTENSION_BAR_HALF_LENGTH * ux, tipX + EXTENSION_BAR_HALF_LENGTH * uy,
                tipY - EXTENSION_BAR_HALF_LENGTH * ux);

        BasicStroke stemStroke =
                new BasicStroke(Leg.WIDTH, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER);
        Area extension = new Area(stemStroke.createStrokedShape(stem));
        extension.add(new Area(new BasicStroke(7f).createStrokedShape(bar)));
        return extension;
    }

    public void drawExtension(Graphics2D g, Endpoint endpoint) {
        Area extension = getExtension(endpoint);
        Stroke oldStroke = g.getStroke();
        Color oldColor = g.getColor();
        try {
            g.setStroke(new BasicStroke(3f));
            g.setColor(Color.BLACK);
            g.draw(extension);

            g.setColor(color);
            g.fill(extension);
        } finally {
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }
    }

    public boolean isLoop() {
        return loop;
    }

    @Override
    public Iterator<Airport> iterator() {
        return Collections.unmodifiableList(stops).iterator();
    }
}
