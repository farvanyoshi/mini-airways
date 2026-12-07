package org.cis1200.airways;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;

/**
 * Airport
 */
public final class Airport implements Drawable {
	private static final double RADIUS = 40;
    private static final double REMOVE_BUTTON_RADIUS = 15;

    // for capacity indicator color
    private static final int INDICATOR_COLOR_STEPS = 21;
    private static final Color[] INTERPOLATE_COLORS = {Color.GREEN, Color.YELLOW, Color.RED};

    public final double x;
    public final double y;

    private Queue<Passenger> passengers;
    private final int capacity = 1000;

    public Airport(double x, double y) {
        this.x = x;
        this.y = y;

        passengers = new ArrayDeque<>();
    }

	public Point2D center() {
        return new Point2D.Double(x, y);
    }

    public boolean contains(Point2D point) {
        // just computes euclidean distance;
        // simpler and cheaper than making a new shape
        return point.distanceSq(center()) <= RADIUS * RADIUS;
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
            g.setColor(getCapacityColor().brighter());
            g.fill(circle);
            
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(3f));
            g.draw(circle);
            drawWaitingPassengers(g);
        } finally {
            g.setStroke(oldStroke);
            g.setColor(oldColor);
        }

    }

    // thought it would be cool to make a color interpolation based indicator
    // for how full the airport was
    //
    // i lowk overengineered the hell out of this
    private Color getCapacityColor() {
        double relCap = (double) passengers.size() / capacity;
        relCap = Math.max(0f, Math.min(1f, relCap)); // just in case
        relCap = Math.round(relCap * (INDICATOR_COLOR_STEPS - 1)) / (INDICATOR_COLOR_STEPS - 1.0);

        double scaled = relCap * (INTERPOLATE_COLORS.length - 1);
        int index = Math.min((int) scaled, INTERPOLATE_COLORS.length - 2);

        Color c1 = INTERPOLATE_COLORS[index];
        Color c2 = INTERPOLATE_COLORS[index + 1];

        double t = (relCap <= 0.5 ? relCap : relCap - 0.5) * 2;

        int r = (int) Math.round(c1.getRed() + t * (c2.getRed() - c1.getRed()));
        int g = (int) Math.round(c1.getGreen() + t * (c2.getGreen() - c1.getGreen()));
        int b = (int) Math.round(c1.getBlue() + t * (c2.getBlue() - c1.getBlue()));

        return new Color(r, g, b);
    }

    private void drawWaitingPassengers(Graphics2D g) {
        int count = passengers.size();
        if (count == 0) return;

        Graphics2D textGraphics = (Graphics2D) g.create();
        try {
            textGraphics.setFont(g.getFont().deriveFont(Font.BOLD, 32f));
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

    private Ellipse2D makeRemoveBack(Point2D center) {
        return new Ellipse2D.Double(
            center.getX() - REMOVE_BUTTON_RADIUS, center.getY() - REMOVE_BUTTON_RADIUS,
            REMOVE_BUTTON_RADIUS * 2, REMOVE_BUTTON_RADIUS * 2
        );
    }

    private Point2D getRemoveCenter() {
        double compDistFromCenter = RADIUS / Math.sqrt(2);
        return new Point2D.Double(x + compDistFromCenter, y - compDistFromCenter);
    }

    public void drawRemoveButton(Graphics2D g) {
        Point2D removeCenter = getRemoveCenter();
        double centerX = removeCenter.getX();
        double centerY = removeCenter.getY();
        Ellipse2D removeBack = makeRemoveBack(removeCenter);
        Line2D toDownRight = new Line2D.Double(
            centerX - 4, centerY - 4,
            centerX + 4, centerY + 4
        );

        Line2D toUpLeft = new Line2D.Double(
            centerX - 4, centerY + 4,
            centerX + 4, centerY - 4
        );

        BasicStroke xStroke = new BasicStroke(
            3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND
        );

        Color oldColor = g.getColor();
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(3f));
            g.draw(removeBack);
            g.setColor(Color.RED);
            g.fill(removeBack);
            g.setColor(Color.WHITE);
            g.fill(xStroke.createStrokedShape(toUpLeft));
            g.fill(xStroke.createStrokedShape(toDownRight));
        } finally {
            g.setColor(oldColor);
            g.setStroke(oldStroke);
        }
    }

    public boolean inRemove(Point2D p) {
        return makeRemoveBack(getRemoveCenter()).contains(p);
    }

    public static double getRadius() {
        return RADIUS;
    }

    // package-private bc GamePanel needs it to spawn passengers
    void enqueuePassenger(Passenger passenger) {
        passengers.add(passenger);
    }

    List<Passenger> waitingPassengers() {
        return List.copyOf(passengers);
    }

    public int receiveArrival(List<Passenger> arrivals) {
        int delivered = 0;
        for (Passenger passenger : arrivals) {
            if (passenger.getDestination() == this) {
                delivered++;
            } else {
                enqueuePassenger(passenger);
                passenger.recordArrival(this);
            }
        }
        return delivered;
    }

    public List<Passenger> prepareDeparture(int capacity, Airport nextStop) {
        List<Passenger> departingPassengers = new ArrayList<>();
        Iterator<Passenger> passengersIterator = passengers.iterator();
        while (passengersIterator.hasNext() && departingPassengers.size() < capacity) {
            Passenger passenger = passengersIterator.next();
            if (passenger.nextStop() == nextStop) {
                departingPassengers.add(passenger);
                passengersIterator.remove();
            }
        }
        return departingPassengers;
    }

    public boolean overflowed() {
        return passengers.size() > capacity;
    }
}
