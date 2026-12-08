package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Airplane
 */
public class Airplane {
    // all the defaults
    private static final double DEFAULT_SPEED = 200;

    private static final Path2D PLANE_SHAPE = createPlaneShape();

    private static final double WAIT_DURATION = 1.0;
    private static final int SEATS_PER_ROW = 2;
    private static final int SEAT_ROWS = 5;
    static final int CAPACITY = SEATS_PER_ROW * SEAT_ROWS;
    private static final double PASSENGER_DOT_DIAMETER = 3.0;
    private static final double SEAT_ROW_SPACING = 5.0;
    private static final double SEAT_PAIR_SPACING = 4.5;
    private static final double FIRST_PASSENGER_DOT_X = (SEAT_ROWS - 1) * SEAT_ROW_SPACING / 2;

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

    record Flight(Route route, Airport lastAirport, Airport destination, int direction,
            double speed, double distance, double waitSeconds, boolean recalled) {}

    Flight flight() {
        return new Flight(route, lastAirport, destination, direction, speed,
                grounded() ? 0 : distanceOnLeg, waitSeconds, recallRequested);
    }

    List<Passenger> onboardPassengers() {
        return List.copyOf(passengers);
    }

    static Airplane restore(Flight saved, List<Passenger> passengers) {
        Airplane airplane = new Airplane(saved.route(), saved.lastAirport(), saved.speed());
        airplane.direction = saved.direction();
        airplane.destination = saved.destination();
        airplane.distanceOnLeg = saved.distance();
        airplane.waitSeconds = saved.waitSeconds();
        airplane.recallRequested = saved.recalled();
        airplane.passengers.addAll(passengers);
        if (saved.destination() != null) {
            // The route may have changed since this plane took off.
            Point2D from = saved.lastAirport().center();
            Point2D to = saved.destination().center();
            airplane.currentLeg = saved.direction() > 0 ? new Leg(from, to) : new Leg(to, from);
        }
        return airplane;
    }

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

        double length = currentLeg.length();
        distanceOnLeg += direction * elapsed * speed;

        boolean arrived = direction > 0 ? distanceOnLeg >= length : distanceOnLeg <= 0;

        return arrived ? doArrival(length) : 0;
    }

    private void doDeparture() {
        int lastAirportIndex = route.indexOf(lastAirport);
        if (lastAirportIndex == -1) {
            return;
        }

        Departure nextDeparture = route.getDeparture(lastAirport, direction);

        currentLeg = nextDeparture.travelLeg();
        destination = nextDeparture.destination();
        direction = nextDeparture.direction();

        distanceOnLeg = direction == 1 ? 0 : currentLeg.length();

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
        passengers.addAll(lastAirport.prepareDeparture(CAPACITY - passengers.size(), destination));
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

    Leg currentLeg() {
        return currentLeg;
    }

    private static Path2D createPlaneShape() {
        // should've just grabbed a plane asset
        // too much time went into making this
        double[][] points = {
            {-2.2, -1.5}, {-2.25, -1.38}, {-2.8, -1.5}, {-2.75, -1.23},
            {-2.33, -1}, {-2.38, -0.25}, {-3.7, -0.25}, {-3.63, 0.13}, {-2.38, 0.4}, {-2.33, 1},
            {-2.075, 1.6}, {-1.82, 1}, {-1.77, 0.4}, {-0.52, 0.13}, {-0.45, -0.25},
            {-1.77, -0.25}, {-1.82, -1}, {-1.4, -1.23}, {-1.35, -1.5}, {-1.9, -1.38},
            {-1.95, -1.5}
        };
        double centerX = -2.075;
        double centerY = 0.05;
        double scale = 16;

        Path2D plane = new Path2D.Double();
        // Sketch up becomes screen right, and sketch right becomes screen down.
        plane.moveTo((points[0][1] - centerY) * scale, (points[0][0] - centerX) * scale);
        for (int i = 1; i < points.length; i++) {
            double[] point = points[i];
            plane.lineTo((point[1] - centerY) * scale, (point[0] - centerX) * scale);
        }
        plane.closePath();
        return plane;
    }

    public void draw(Graphics2D g) {
        if (grounded()) {
            return;
        }

        Graphics2D planeGraphics = (Graphics2D) g.create();
        try {
            planeGraphics.transform(flightTransform());
            drawSilhouette(planeGraphics);
            drawPassengers(planeGraphics);
        } finally {
            planeGraphics.dispose();
        }
    }

    boolean contains(Point2D point) {
        return !grounded() && flightTransform().createTransformedShape(PLANE_SHAPE).contains(point);
    }

    private AffineTransform flightTransform() {
        Point2D midpoint = currentLeg.getDrawPosition(distanceOnLeg);
        Point2D legComp = currentLeg.getLengthComponents();
        double angle = Math.atan2(direction * legComp.getY(), direction * legComp.getX());
        AffineTransform transform =
                AffineTransform.getTranslateInstance(midpoint.getX(), midpoint.getY());
        transform.rotate(angle);
        return transform;
    }

    static void drawIcon(Graphics2D g, double x, double y, double scale) {
        Graphics2D icon = (Graphics2D) g.create();
        try {
            icon.translate(x, y);
            icon.scale(scale, scale);
            drawSilhouette(icon);
        } finally {
            icon.dispose();
        }
    }

    private static void drawSilhouette(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fill(PLANE_SHAPE);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(PLANE_SHAPE);
    }

    private void drawPassengers(Graphics2D g) {
        if (passengers.isEmpty()) {
            return;
        }

        double radius = PASSENGER_DOT_DIAMETER / 2;
        Ellipse2D dot = new Ellipse2D.Double();
        for (int i = 0; i < passengers.size(); i++) {
            int row = i / SEATS_PER_ROW;
            int seat = i % SEATS_PER_ROW;
            double x = FIRST_PASSENGER_DOT_X - row * SEAT_ROW_SPACING;
            double y = (seat - 0.5) * SEAT_PAIR_SPACING;

            // didn't know i can just move shapes around like this
            dot.setFrame(x - radius, y - radius, PASSENGER_DOT_DIAMETER, PASSENGER_DOT_DIAMETER);
            g.fill(dot);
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
