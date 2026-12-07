package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

public class GamePanelTest {
    private static final AirportSpec A = new AirportSpec("A", 0.25, 0.5, 0);
    private static final AirportSpec B = new AirportSpec("B", 0.5, 0.5, 0);
    private static final AirportSpec C = new AirportSpec("C", 0.75, 0.5, 0);
    private static final MapDefinition TEST_MAP = new MapDefinition("Test", List.of(A, B, C));

    @Test
    public void testMapSortsOpeningTimesAndKeepsEqualTimesInOrder() {
        AirportSpec late = new AirportSpec("Late", -0.5, 1.5, 4);
        List<AirportSpec> specs = new ArrayList<>(List.of(late, B, A));
        MapDefinition map = new MapDefinition("Test", specs);

        assertEquals(0.0, late.normX());
        assertEquals(1.0, late.normY());
        assertEquals(List.of(B, A, late), map.airports());
        assertEquals(List.of(late, B, A), specs);
    }

    @Test
    public void testDefaultMapOpensAirportsOnSchedule() throws Exception {
        MapDefinition map;
        try (InputStream input = getClass().getResourceAsStream("/default.json")) {
            assertNotNull(input);
            map = new Gson().fromJson(
                new InputStreamReader(input, StandardCharsets.UTF_8), MapDefinition.class
            );
        }
        withGamePanel(panel -> {
            panel.startNewGame(map);
            AirportSpec first = map.airports().getFirst();
            AirportSpec later = map.airports().getLast();

            assertNotNull(panel.airportAt(mapPoint(first)));
            assertNull(panel.airportAt(mapPoint(later)));
            panel.advanceGame(later.opensAtSeconds() - 0.25);
            assertNull(panel.airportAt(mapPoint(later)));
            panel.advanceGame(0.25);
            Airport opened = panel.airportAt(mapPoint(later));
            assertNotNull(opened);
            panel.advanceGame(0.25);
            assertSame(opened, panel.airportAt(mapPoint(later)));

            panel.startNewGame(map);
            assertNull(panel.airportAt(mapPoint(later)));
        });
    }

    @Test
    public void testSpawningWaitsForTheIntervalAndUsesDifferentAirports() throws Exception {
        withGamePanel(panel -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            Airport c = panel.airportAt(mapPoint(C));

            panel.advanceGame(2.75);
            for (Airport origin : List.of(a, b, c)) {
                assertTrue(origin.waitingPassengers().isEmpty());
            }
            panel.advanceGame(0.25);
            int count = 0;
            for (Airport origin : List.of(a, b, c)) {
                for (Passenger passenger : origin.waitingPassengers()) {
                    assertNotSame(origin, passenger.getDestination());
                    count++;
                }
            }
            assertTrue(count >= 2 && count <= 6);
        });
    }

    @Test
    public void testRouteDragUsesScaledAndCenteredMouseCoordinates() throws Exception {
        withGamePanel(panel -> {
            panel.setSize(800, 600);
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));

            drag(panel, 200, 300, 400, 300);

            assertEquals(1, panel.getFreePlanes());
            assertEquals(List.of(b), panel.findItinerary(a, b));
        });
    }

    @Test
    public void testRouteChangesInvalidateItinerariesAndReplanWaitingPassengers() throws Exception {
        withGamePanel(panel -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            Airport c = panel.airportAt(mapPoint(C));
            Passenger passenger = new Passenger(c);
            panel.planTrip(passenger, a);
            a.enqueuePassenger(passenger);
            assertNull(passenger.nextStop());

            drag(panel, 400, 450, 800, 450);
            drag(panel, 838, 450, 1200, 450);
            assertEquals(List.of(b, c), passenger.remainingStops());
            assertEquals(List.of(b, a), panel.findItinerary(c, a));
            assertSame(panel.findItinerary(a, c), panel.findItinerary(a, c));

            drag(panel, 400, 460, 1200, 450);
            
            Passenger direct = new Passenger(c);
            panel.planTrip(direct, a);
            a.enqueuePassenger(direct);
            assertEquals(List.of(c), direct.remainingStops());
            assertEquals(List.of(b, c), passenger.remainingStops());

            clickRemove(panel, a);
            assertEquals(List.of(b, c), direct.remainingStops());
            assertEquals(List.of(b, c), panel.findItinerary(a, c));
        });
    }

    @Test
    public void testClosingLoopUsesThePlanesDirectionForItineraries() throws Exception {
        withGamePanel(panel -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            Airport c = panel.airportAt(mapPoint(C));
            drag(panel, 400, 450, 800, 450);
            drag(panel, 838, 450, 1200, 450);
            assertEquals(List.of(b, a), panel.findItinerary(c, a));

            drag(panel, 1238, 450, 400, 450);
            assertEquals(List.of(a), panel.findItinerary(c, a));
            assertEquals(List.of(b, c), panel.findItinerary(a, c));
        });
    }

    @Test
    public void testDeletingRouteReturnsPlaneToFleetOnceAfterItLands() throws Exception {
        withGamePanel(panel -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            drag(panel, 400, 450, 800, 450);
            panel.advanceGame(0);
            panel.advanceGame(0.5);
            int activeColor = renderedPixel(panel, 600, 450);

            clickRemove(panel, a);
            assertTrue(panel.findItinerary(a, b).isEmpty());
            int fadedColor = renderedPixel(panel, 600, 450);
            assertNotEquals(activeColor, fadedColor);
            assertNotEquals(panel.getBackground().getRGB(), fadedColor);
            panel.advanceGame(1);
            assertEquals(1, panel.getFreePlanes());
            panel.advanceGame(0.5);
            assertEquals(panel.getBackground().getRGB(), renderedPixel(panel, 600, 450));
            panel.advanceGame(0);
            assertEquals(2, panel.getFreePlanes());
            panel.advanceGame(0);
            assertEquals(2, panel.getFreePlanes());
        });
    }

    @Test
    public void testGameOverReportsScoreOnceAndRestartResetsTheRound() throws Exception {
        List<Integer> finalScores = new ArrayList<>();
        withGamePanel(finalScores::add, panel -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            drag(panel, 400, 450, 800, 450);

            Passenger passenger = new Passenger(b);
            panel.planTrip(passenger, a);
            a.enqueuePassenger(passenger);
            panel.advanceGame(0);
            panel.advanceGame(2);
            assertEquals(1, panel.completedJourneys);

            for (int i = 0; i <= Airport.CAPACITY; i++) {
                a.enqueuePassenger(new Passenger(b));
            }
            panel.advanceGame(0);
            panel.advanceGame(0);
            assertEquals(List.of(1), finalScores);

            panel.startNewGame(TEST_MAP);
            Airport newA = panel.airportAt(mapPoint(A));
            Airport newB = panel.airportAt(mapPoint(B));
            assertNotSame(a, newA);
            assertTrue(newA.waitingPassengers().isEmpty());
            assertTrue(panel.findItinerary(newA, newB).isEmpty());
            assertTrue(panel.findItinerary(a, b).isEmpty());
            assertEquals(0, panel.completedJourneys);
            assertEquals(2, panel.getFreePlanes());
        });
    }

    private Point2D mapPoint(AirportSpec spec) {
        return new Point2D.Double(
            spec.normX() * GamePanel.DEFAULT_WIDTH, spec.normY() * GamePanel.DEFAULT_HEIGHT
        );
    }

    private void drag(GamePanel panel, int fromX, int fromY, int toX, int toY) {
        mouse(panel, MouseEvent.MOUSE_PRESSED, fromX, fromY);
        mouse(panel, MouseEvent.MOUSE_DRAGGED, toX, toY);
        mouse(panel, MouseEvent.MOUSE_RELEASED, toX, toY);
    }

    private void clickRemove(GamePanel panel, Airport airport) {
        int offset = (int) Math.round(Airport.getRadius() / Math.sqrt(2));
        int x = (int) airport.x + offset;
        int y = (int) airport.y - offset;
        mouse(panel, MouseEvent.MOUSE_PRESSED, x, y);
        mouse(panel, MouseEvent.MOUSE_RELEASED, x, y);
    }

    private void mouse(GamePanel panel, int event, int x, int y) {
        panel.dispatchEvent(new MouseEvent(panel, event, 0, 0, x, y, 1, false));
    }

    private int renderedPixel(GamePanel panel, int x, int y) {
        BufferedImage image = new BufferedImage(
            panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB
        );
        Graphics2D graphics = image.createGraphics();
        try {
            panel.paintComponent(graphics);
            return image.getRGB(x, y);
        } finally {
            graphics.dispose();
        }
    }

    private void withGamePanel(Consumer<GamePanel> test) throws Exception {
        withGamePanel(score -> {}, test);
    }

    private void withGamePanel(IntConsumer onGameOver, Consumer<GamePanel> test) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GamePanel panel = new GamePanel(new JLabel(), new JLabel(), new JLabel(), onGameOver);
            panel.setSize(panel.getPreferredSize());
            try {
                test.accept(panel);
            } finally {
                panel.stopGame();
            }
        });
    }
}
