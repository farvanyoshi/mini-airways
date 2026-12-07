package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

public class GamePanelTest {
    private static final AirportSpec A = new AirportSpec(0.25, 0.5, 0);
    private static final AirportSpec B = new AirportSpec(0.5, 0.5, 0);
    private static final AirportSpec C = new AirportSpec(0.75, 0.5, 0);
    private static final MapDefinition TEST_MAP = new MapDefinition(List.of(A, B, C));

    @Test
    public void testRouteDragCoords() throws Exception {
        withGamePanel((panel, game) -> {
            panel.setSize(800, 600);
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));

            drag(panel, 200, 300, 400, 300);

            assertEquals(1, game.getFreePlanes());
            assertEquals(List.of(b), game.findItinerary(a, b));
        });
    }

    @Test
    public void testPlaneRecallOnRouteDeletion() throws Exception {
        withGamePanel((panel, game) -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            drag(panel, 400, 450, 800, 450);
            panel.advanceGame(0);
            panel.advanceGame(0.5);
            int activeColor = renderedPixel(panel, 600, 450);

            clickRemove(panel, a);
            assertTrue(game.findItinerary(a, b).isEmpty());
            int fadedColor = renderedPixel(panel, 600, 450);
            assertNotEquals(activeColor, fadedColor);
            assertNotEquals(panel.getBackground().getRGB(), fadedColor);
            panel.advanceGame(1);
            assertEquals(1, game.getFreePlanes());
            panel.advanceGame(0.5);
            assertEquals(panel.getBackground().getRGB(), renderedPixel(panel, 600, 450));
            panel.advanceGame(0);
            assertEquals(2, game.getFreePlanes());
            panel.advanceGame(0);
            assertEquals(2, game.getFreePlanes());
        });
    }

    @Test
    public void testGameOver() throws Exception {
        List<Integer> finalScores = new ArrayList<>();
        withGamePanel(finalScores::add, (panel, game) -> {
            panel.startNewGame(TEST_MAP);
            Airport a = panel.airportAt(mapPoint(A));
            Airport b = panel.airportAt(mapPoint(B));
            drag(panel, 400, 450, 800, 450);

            game.addPassenger(a, b);
            panel.advanceGame(0);
            panel.advanceGame(2);
            assertEquals(1, game.getCompletedJourneys());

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
            assertTrue(game.findItinerary(newA, newB).isEmpty());
            assertTrue(game.findItinerary(a, b).isEmpty());
            assertEquals(0, game.getCompletedJourneys());
            assertEquals(2, game.getFreePlanes());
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

    private void withGamePanel(BiConsumer<GamePanel, GameState> test) throws Exception {
        withGamePanel(score -> {}, test);
    }

    // i'm hoping this lets me test the panels but i don't fully understand it
    private void withGamePanel(IntConsumer onGameOver, BiConsumer<GamePanel, GameState> test) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameState game = new GameState();
            GamePanel panel = new GamePanel(game, new JLabel(), new JLabel(), new JLabel(), onGameOver);
            panel.setSize(panel.getPreferredSize());
            try {
                test.accept(panel, game);
            } finally {
                panel.stopGame();
            }
        });
    }
}
