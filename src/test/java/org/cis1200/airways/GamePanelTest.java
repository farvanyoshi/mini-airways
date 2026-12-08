package org.cis1200.airways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

public class GamePanelTest {
    private static final AirportSpec A = new AirportSpec(0.25, 0.5, 0);
    private static final AirportSpec B = new AirportSpec(0.5, 0.5, 0);
    private static final AirportSpec C = new AirportSpec(0.75, 0.5, 0);
    private static final MapDefinition TEST_MAP = new MapDefinition(List.of(A, B, C));

    @Test
    public void testRouteColorsDimWhenFreeAndPreventASeventhRoute() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameState game = new GameState();
            GamePanel panel = new GamePanel(game, new JLabel(), new JLabel(), new JLabel(),
                    score -> {
                    });
            try {
                panel.setSize(800, 600);
                panel.startNewGame(TEST_MAP);
                JComponent colors = panel.getRouteColorStrip();
                colors.setSize(colors.getPreferredSize());
                int unusedYellow = renderedOverlayPixel(colors, 16, 16);
                drag(panel, 200, 300, 400, 300);
                assertEquals(Color.YELLOW.getRGB(), renderedOverlayPixel(colors, 16, 16));
                for (Color color : List.of(Color.RED, Color.BLUE, Color.CYAN, Color.GREEN,
                             Color.ORANGE)) {
                    game.addRoute(new Route(game.airports().subList(0, 2), color));
                }
                drag(panel, 600, 300, 400, 300);
                assertEquals(6, game.routes().size());

                Route first = game.routes().get(0);
                game.removeStop(first, first.getFirst());
                assertEquals(unusedYellow, renderedOverlayPixel(colors, 16, 16));
                drag(panel, 600, 300, 400, 300);
                assertEquals(6, game.routes().size());
                assertEquals(Color.YELLOW, game.routes().get(5).getColor());
            } finally {
                panel.stopGame();
            }
        });
    }

    @Test
    public void testPausedRoundAllowsEditsAndPlaneDragsBeforeReturningHome() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameState game = new GameState();
            GamePanel panel =
                    new GamePanel(game, new JLabel(), new JLabel(), new JLabel(), score -> {
                    });
            try {
                checkPausedRound(panel, game);
            } finally {
                panel.stopGame();
            }
        });
    }

    private void checkPausedRound(GamePanel panel, GameState game) {
        JLayeredPane layers = new JLayeredPane();
        layers.setSize(800, 600);
        panel.setSize(800, 600);
        layers.add(panel, JLayeredPane.DEFAULT_LAYER);
        JButton fleet = panel.createFleetButton();
        fleet.setBounds(372, 528, 56, 56);
        layers.add(fleet, JLayeredPane.PALETTE_LAYER);
        JComponent preview = panel.getPlaneDragPreview();
        preview.setBounds(0, 0, 800, 600);
        layers.add(preview, JLayeredPane.DRAG_LAYER);

        panel.startNewGame(TEST_MAP);
        drag(panel, 200, 300, 400, 300);
        panel.advanceGame(0);
        panel.advanceGame(0.5);
        Airplane first = game.airplanes().get(0);

        assertTrue(panel.pauseRound());
        panel.advanceGame(20);
        assertEquals(0.5, panel.captureRound().state().elapsed(), 1e-9);
        assertEquals(100, first.flight().distance(), 1e-9);

        drag(panel, 419, 300, 600, 300);
        assertEquals(3, game.routes().get(0).numStops());
        mouse(fleet, MouseEvent.MOUSE_PRESSED, 28, 28);
        mouse(fleet, MouseEvent.MOUSE_DRAGGED, 575 - fleet.getX(), 300 - fleet.getY());
        assertNotEquals(0, renderedOverlayPixel(preview, 575, 300) >>> 24);
        mouse(fleet, MouseEvent.MOUSE_RELEASED, 575 - fleet.getX(), 300 - fleet.getY());
        assertSame(game.airports().get(game.airports().size() - 1),
                game.airplanes().get(game.airplanes().size() - 1).getLastAirport());
        assertEquals(0, game.getFreePlanes());
        assertEquals(Color.GRAY.getRGB(), renderedOverlayPixel(fleet, 28, 9));

        drag(panel, 250, 300, 400, 556);
        assertTrue(first.recalled());
        panel.suspendRound();
        panel.advanceGame(20);
        assertTrue(panel.hasSuspendedRound());
        assertEquals(0, game.getFreePlanes());

        panel.resumeRound();
        panel.advanceGame(1.5);
        panel.advanceGame(0);
        assertFalse(panel.hasSuspendedRound());
        assertEquals(1, game.getFreePlanes());
        assertEquals(1, game.airplanes().size());
    }

    private void drag(GamePanel panel, int fromX, int fromY, int toX, int toY) {
        mouse(panel, MouseEvent.MOUSE_PRESSED, fromX, fromY);
        mouse(panel, MouseEvent.MOUSE_DRAGGED, toX, toY);
        mouse(panel, MouseEvent.MOUSE_RELEASED, toX, toY);
    }

    private void mouse(JComponent component, int event, int x, int y) {
        int button = event == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        component.dispatchEvent(new MouseEvent(component, event, 0, 0, x, y, 1, false, button));
    }

    private int renderedOverlayPixel(JComponent component, int x, int y) {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.translate(-x, -y);
            component.paint(graphics);
            return image.getRGB(0, 0);
        } finally {
            graphics.dispose();
        }
    }
}
