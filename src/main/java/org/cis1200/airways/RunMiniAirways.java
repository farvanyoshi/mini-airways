package org.cis1200.airways;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.function.Consumer;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Game Main class that specifies the frame and widgets of the GUI
 */
public class RunMiniAirways implements Runnable {
    private static final int HOME_BUTTON_WIDTH = 240;
    private static final int HOME_BUTTON_HEIGHT = 52;

    private static final int BUTTON_GAP = 12;

    private static final int REFERENCE_WIDTH = 1600;
    private static final int REFERENCE_HEIGHT = 900;

    private static final int TITLE_GAP = 20;

    private static final int SHORT_MAP_BUTTON_WIDTH = 44;
    private static final int LONG_MAP_BUTTON_WIDTH = 112;
    private static final int MAP_BUTTON_HEIGHT = 44;

    private static final float TITLE_FONT_SIZE = 36f;
    private static final float SCORE_FONT_SIZE = 24f;
    private static final float GAME_BUTTON_FONT = 16f;

    public void run() {
        final JFrame frame = new JFrame("Top Level Frame");
        final CardLayout screens = new CardLayout();
        final JPanel cards = new JPanel(screens);

        // Home screen
        final JPanel home = new JPanel(new GridBagLayout());

        final JPanel homeLayout = new JPanel();
        homeLayout.setLayout(new BoxLayout(homeLayout, BoxLayout.Y_AXIS));

        final JPanel homeButtons = new JPanel();
        homeButtons.setLayout(new BoxLayout(homeButtons, BoxLayout.X_AXIS));
        homeButtons.setAlignmentX(Component.CENTER_ALIGNMENT);

        final JLabel title = new JLabel("Mini Airways");
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        
        // TODO: edit Swing "Look & Feel"
        final JButton play = new JButton("New Game");
        play.addActionListener(event -> screens.show(cards, "chooseMap"));
        sizeButton(play, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        
        final JButton instructionButton = new JButton("How to Play");
        instructionButton.addActionListener(event -> showInstructions(frame));
        sizeButton(instructionButton, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        
        final JButton exit = new JButton("Exit");
        exit.addActionListener(event ->
            frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING))
        );
        sizeButton(exit, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        
        homeButtons.add(play);
        homeButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        homeButtons.add(instructionButton);
        homeButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        homeButtons.add(exit);
        
        homeLayout.add(title);
        homeLayout.add(Box.createVerticalStrut(TITLE_GAP));
        homeLayout.add(homeButtons);

        home.add(homeLayout);

        // Loss screen
        final JPanel loss = new JPanel(new GridBagLayout());

        final JPanel lossLayout = new JPanel();
        lossLayout.setLayout(new BoxLayout(lossLayout, BoxLayout.Y_AXIS));
        loss.add(lossLayout);

        final JPanel lossButtons = new JPanel();
        lossButtons.setLayout(new BoxLayout(lossButtons, BoxLayout.X_AXIS));
        lossButtons.setAlignmentX(Component.CENTER_ALIGNMENT);

        final JLabel finalScore = new JLabel();
        finalScore.setAlignmentX(Component.CENTER_ALIGNMENT);

        final JButton playAgain = new JButton("Play Again");
        playAgain.addActionListener(event -> screens.show(cards, "chooseMap"));
        sizeButton(playAgain, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);

        final JButton returnHome = new JButton("Home");
        returnHome.addActionListener(event -> screens.show(cards, "home"));
        sizeButton(returnHome, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);

        lossButtons.add(playAgain);
        lossButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        lossButtons.add(returnHome);

        lossLayout.add(finalScore);
        lossLayout.add(Box.createVerticalStrut(BUTTON_GAP));
        lossLayout.add(lossButtons);

        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_FONT_SIZE));
        finalScore.setFont(finalScore.getFont().deriveFont(Font.BOLD, SCORE_FONT_SIZE));

        // Game board and live status
        final JLabel status = new JLabel("Running...");
        final JLabel freePlanes = new JLabel();
        final JLabel delivered = new JLabel("Passengers delivered: 0");
        final GamePanel gamePanel = new GamePanel(
            status, freePlanes, delivered,
            score -> {
                finalScore.setText("Final score: " + score);
                screens.show(cards, "gameOver");
            }
        );

        // Map selection
        final JPanel chooseMap = new JPanel(new GridBagLayout());

        final JPanel mapLayout = new JPanel();
        mapLayout.setLayout(new BoxLayout(mapLayout, BoxLayout.Y_AXIS));

        final JPanel mapButtons = new JPanel();
        mapButtons.setLayout(new BoxLayout(mapButtons, BoxLayout.X_AXIS));

        final JLabel mapTitle = new JLabel("Choose a Map");

        // you can do this in Ocaml so might as well try it in java
        final Consumer<MapSource> setupGame = source -> {
            try {
                final MapDefinition map = source.load();
                if (map == null) {
                    return;
                }

                screens.show(cards, "game");
                gamePanel.startNewGame(map);
            } catch (final IOException e) {
                JOptionPane.showMessageDialog(
                    frame, e.getMessage(), "Couldn't load map", JOptionPane.ERROR_MESSAGE
                );
            }
        };

        final JButton defaultMap = new JButton("Default Map");
        defaultMap.addActionListener(event -> setupGame.accept(this::loadDefaultMap));

        // fun closure to turn 1-arg function into 0-arg
        final JButton customMap = new JButton("Custom Map");
        customMap.addActionListener(event -> setupGame.accept(() -> loadCustomMap(frame)));

        mapTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        mapTitle.setFont(mapTitle.getFont().deriveFont(Font.BOLD, 36f));
        mapButtons.setAlignmentX(Component.CENTER_ALIGNMENT);

        mapButtons.add(defaultMap);
        mapButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        mapButtons.add(customMap);

        mapLayout.add(mapTitle);
        mapLayout.add(Box.createVerticalStrut(TITLE_GAP));
        mapLayout.add(mapButtons);
        chooseMap.add(mapLayout);

        // Button resizer
        cards.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int height = cards.getHeight();
                int width = cards.getWidth();

                double ratio = Math.clamp(
                    Math.min(width / (double) REFERENCE_WIDTH, height / (double) REFERENCE_HEIGHT),
                    0.85,
                    1.25
                );

                sizeButton(play, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(instructionButton, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(exit, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);

                sizeButton(playAgain, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(returnHome, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);

                title.setFont(title.getFont().deriveFont(Font.BOLD, (float) (36 * ratio)));
                finalScore.setFont(finalScore.getFont().deriveFont(Font.BOLD, (float) (24 * ratio)));

                sizeButton(defaultMap, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(customMap, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                mapTitle.setFont(mapTitle.getFont().deriveFont(Font.BOLD, (float) (36 * ratio)));

                cards.revalidate();
            }
        });

        // In-game controls
        final JPanel gameInfo = new JPanel();
        gameInfo.add(delivered);

        JButton gameHelp = new JButton("?");
        gameHelp.setToolTipText("How to Play");
        gameHelp.addActionListener(event -> {
            gamePanel.stopGame();
            try {
                showInstructions(frame);
            } finally {
                gamePanel.startClock();
            }
        });
        gameInfo.add(gameHelp);

        final JPanel backArrow = new JPanel();
        final JButton back = new JButton("←");
        back.addActionListener(event -> {
            gamePanel.stopGame();
            screens.show(cards, "home");
        });
        backArrow.add(back);

        final JPanel fleet = new JPanel();

        final JButton unassignPlane = new JButton("- Plane");
        unassignPlane.addActionListener(event -> {
            gamePanel.requestRecallFromSelected();
        });

        final JButton assignPlane = new JButton("+ Plane");
        assignPlane.addActionListener(event -> {
            gamePanel.assignPlaneToSelected();
        });

        fleet.add(freePlanes);
        fleet.add(unassignPlane);
        fleet.add(assignPlane);

        sizeButton(back, SHORT_MAP_BUTTON_WIDTH, MAP_BUTTON_HEIGHT, 1.0);
        sizeButton(gameHelp, SHORT_MAP_BUTTON_WIDTH, MAP_BUTTON_HEIGHT, 1.0);
        sizeButton(unassignPlane, LONG_MAP_BUTTON_WIDTH, MAP_BUTTON_HEIGHT, 1.0);
        sizeButton(assignPlane, LONG_MAP_BUTTON_WIDTH, MAP_BUTTON_HEIGHT, 1.0);

        freePlanes.setFont(freePlanes.getFont().deriveFont(Font.BOLD, GAME_BUTTON_FONT));
        delivered.setFont(delivered.getFont().deriveFont(Font.BOLD, GAME_BUTTON_FONT));

        // Layer the controls over the board and register the cards
        final JLayeredPane layers = new JLayeredPane() {
            @Override
            public Dimension getPreferredSize() {
                return gamePanel.getPreferredSize();
            }

            @Override
            public void doLayout() {
                gamePanel.setBounds(0, 0, getWidth(), getHeight());

                final Dimension clockSize = gameInfo.getPreferredSize();
                gameInfo.setBounds(getWidth() - clockSize.width - 16, 16, clockSize.width, clockSize.height);

                final Dimension arrowSize = backArrow.getPreferredSize();
                backArrow.setBounds(16, 16, arrowSize.width, arrowSize.height);

                final Dimension fleetSize = fleet.getPreferredSize();
                fleet.setBounds((getWidth() - fleetSize.width) / 2, getHeight() - fleetSize.height - 16, fleetSize.width, fleetSize.height);
            }
        };

        layers.add(gamePanel, JLayeredPane.DEFAULT_LAYER);
        layers.add(gameInfo, JLayeredPane.PALETTE_LAYER);
        layers.add(backArrow, JLayeredPane.PALETTE_LAYER);
        layers.add(fleet, JLayeredPane.PALETTE_LAYER);

        cards.add(home, "home");
        cards.add(chooseMap, "chooseMap");
        cards.add(layers, "game");
        cards.add(loss, "gameOver");
        frame.add(cards, BorderLayout.CENTER);

        // put the frame on the screen
        frame.pack();
        frame.setExtendedState(frame.getExtendedState() | JFrame.MAXIMIZED_BOTH);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    private void showInstructions(JFrame frame) {
        String instructions = """
        Welcome to Mini Airways!
        The goal is simple: deliver as many passengers for as long as possible without any airports overcrowding.
        Passengers accumulate over time, and as the game goes on, new airports will also appear.
        You have a limited number of planes to allocate across your routes, so use them wisely!

        Here are the tools you get.
        - Route building: Drag from one airport to another to create a route
        - Route editing: Click a route to select it. The little end handles that appear can be used to extend it, or click the red x above a stop to remove that stop.
            - You can make loops! Planes on looping routes only fly in one direction, instead of flipping at endpoints.
        - Plane managing: After selecting a route, click "+ Plane" or "- Plane" to assign or recall planes from a route.
            - Recalled planes will continue on their current route until the next stop, at which point they will return to your fleet.
        """;

        JOptionPane.showMessageDialog(
            frame, instructions, "How to Play", JOptionPane.INFORMATION_MESSAGE
        );
    }

    // stupid functional thing won't work unless i add this guy
    @FunctionalInterface
    private interface MapSource {
        MapDefinition load() throws IOException;
    }

    private MapDefinition loadDefaultMap() throws IOException {
        try (InputStream input = RunMiniAirways.class.getResourceAsStream("/default.csv")) {
            if (input == null) {
                throw new IOException("Could not find default.csv");
            }
            return parseMap(input);
        }
    }

    private MapDefinition loadCustomMap(final Component parent) throws IOException {
        // i'm guessing that this just uses the underlying os file picker
        final JFileChooser filePicker = new JFileChooser();
        filePicker.setFileFilter(new FileNameExtensionFilter("CSV map files (*.csv)", "csv"));
        filePicker.setAcceptAllFileFilterUsed(false);

        if (filePicker.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        final Path path = filePicker.getSelectedFile().toPath();
        try (InputStream input = Files.newInputStream(path)) {
            return parseMap(input);
        }
    }

    private MapDefinition parseMap(final InputStream input) throws IOException {
        final BufferedReader mapReader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        if (!mapReader.readLine().equals("normX,normY,opensAtSeconds")) {
            throw new IOException("Malformed CSV header");
        }

        final ArrayList<AirportSpec> parsed = new ArrayList<>();
        int lineCounter = 1; // for displaying errors in formatting
        String line = mapReader.readLine();
        try {
            while (line != null) {
                final String[] fields = line.split(",", -1); // use -1 to always grab every part (even empty)
                if (fields.length != 3) {
                    throw new IOException("Incorrect number of fields on line " + lineCounter);
                }
                final double x = Double.parseDouble(fields[0].strip());
                final double y = Double.parseDouble(fields[1].strip());
                final int opensAtSeconds = Integer.parseInt(fields[2].strip());
                parsed.add(new AirportSpec(x, y, opensAtSeconds));

                line = mapReader.readLine();
                lineCounter++;
            }
        } catch (final NumberFormatException e) {
            throw new IOException("Parse error on line " + lineCounter + ": ", e);
        }
        return new MapDefinition(parsed);
    }

    private void sizeButton(JButton button, int width, int height, double scale) {
        Dimension size = new Dimension(
            (int) Math.round(width * scale),
            (int) Math.round(height * scale)
        );

        button.setPreferredSize(size);
        button.setMaximumSize(size);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setFont(button.getFont().deriveFont((float) (16 * scale)));
    }
}
