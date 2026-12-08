package org.cis1200.airways;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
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

    private static final int HUD_BUTTON_SIZE = 56;

    private static final float TITLE_FONT_SIZE = 36f;
    private static final float SCORE_FONT_SIZE = 24f;
    private static final float HUD_TEXT_FONT_SIZE = 24f;
    private static final float HUD_ICON_FONT_SIZE = 26f;
    private static final float INSTRUCTIONS_FONT_SIZE = 18f;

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
        exit.addActionListener(
                event -> frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)));
        sizeButton(exit, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);

        homeButtons.add(play);
        homeButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        homeButtons.add(instructionButton);
        homeButtons.add(Box.createHorizontalStrut(BUTTON_GAP));
        homeButtons.add(exit);

        final JPanel savedGameButtons =
                new JPanel(new FlowLayout(FlowLayout.CENTER, BUTTON_GAP, 0));
        final JButton loadGame = new JButton("Load Game");
        final JButton resumeGame = new JButton("Resume Game");
        sizeButton(loadGame, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        sizeButton(resumeGame, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        resumeGame.setVisible(false);
        savedGameButtons.add(loadGame);
        savedGameButtons.add(resumeGame);

        homeLayout.add(title);
        homeLayout.add(Box.createVerticalStrut(TITLE_GAP));
        homeLayout.add(homeButtons);
        homeLayout.add(Box.createVerticalStrut(BUTTON_GAP));
        homeLayout.add(savedGameButtons);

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
        final GamePanel gamePanel = new GamePanel(status, freePlanes, delivered, score -> {
            finalScore.setText("Final score: " + score);
            screens.show(cards, "gameOver");
        });

        final JPanel pauseMenu = new JPanel();
        pauseMenu.setLayout(new BoxLayout(pauseMenu, BoxLayout.Y_AXIS));
        pauseMenu.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        pauseMenu.setVisible(false);

        final Runnable showGame = () -> {
            pauseMenu.setVisible(false);
            resumeGame.setVisible(false);
            screens.show(cards, "game");
        };
        final JButton resume = new JButton("Resume");
        final JButton save = new JButton("Save Game");
        final JButton backHome = new JButton("Back to Home");
        for (JButton button : new JButton[] {resume, save, backHome}) {
            sizeButton(button, 190, 44, 1.0);
        }
        final JLabel pausedTitle = new JLabel("Paused");
        pausedTitle.setFont(pausedTitle.getFont().deriveFont(Font.BOLD, SCORE_FONT_SIZE));
        pausedTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        pauseMenu.add(pausedTitle);
        pauseMenu.add(Box.createVerticalStrut(BUTTON_GAP));
        pauseMenu.add(resume);
        pauseMenu.add(Box.createVerticalStrut(BUTTON_GAP));
        pauseMenu.add(save);
        pauseMenu.add(Box.createVerticalStrut(BUTTON_GAP));
        pauseMenu.add(backHome);

        resume.addActionListener(event -> {
            showGame.run();
            gamePanel.resumeRound();
        });
        resumeGame.addActionListener(event -> {
            if (!gamePanel.hasSuspendedRound()) {
                return;
            }
            showGame.run();
            gamePanel.resumeRound();
        });
        save.addActionListener(event -> saveGame(frame, gamePanel));
        backHome.addActionListener(event -> {
            gamePanel.suspendRound();
            pauseMenu.setVisible(false);
            resumeGame.setVisible(gamePanel.hasSuspendedRound());
            screens.show(cards, "home");
        });
        loadGame.addActionListener(event -> {
            JFileChooser picker = airMapPicker();
            if (picker.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            try {
                AirMap.SavedGame saved = AirMap.read(picker.getSelectedFile().toPath());
                if (!confirmReplaceRound(frame, gamePanel)) {
                    return;
                }
                gamePanel.loadRound(saved);
                showGame.run();
            } catch (IOException e) {
                showFileError(frame, "Couldn't load game", e);
            }
        });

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
                if (map == null || !confirmReplaceRound(frame, gamePanel)) {
                    return;
                }

                gamePanel.startNewGame(map);
                showGame.run();
            } catch (final IOException e) {
                JOptionPane.showMessageDialog(
                        frame, e.getMessage(), "Couldn't load map", JOptionPane.ERROR_MESSAGE);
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
        final JButton mapHome = new JButton("Home");
        sizeButton(mapHome, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, 1.0);
        mapHome.addActionListener(event -> screens.show(cards, "home"));
        mapLayout.add(Box.createVerticalStrut(BUTTON_GAP));
        mapLayout.add(mapHome);
        chooseMap.add(mapLayout);

        // Button resizer
        cards.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int height = cards.getHeight();
                int width = cards.getWidth();

                double ratio = uiScale(width, height);

                sizeButton(play, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(instructionButton, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(exit, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(loadGame, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(resumeGame, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);

                sizeButton(playAgain, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(returnHome, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);

                title.setFont(title.getFont().deriveFont(Font.BOLD, (float) (36 * ratio)));
                finalScore.setFont(
                        finalScore.getFont().deriveFont(Font.BOLD, (float) (24 * ratio)));

                sizeButton(defaultMap, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(customMap, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                sizeButton(mapHome, HOME_BUTTON_WIDTH, HOME_BUTTON_HEIGHT, ratio);
                mapTitle.setFont(mapTitle.getFont().deriveFont(Font.BOLD, (float) (36 * ratio)));

                cards.revalidate();
            }
        });

        // In-game controls
        final JPanel gameInfo = new JPanel();
        gameInfo.add(delivered);
        gameInfo.add(Box.createHorizontalStrut(BUTTON_GAP));

        JButton gameHelp = new JButton("?");
        gameHelp.setToolTipText("How to Play");
        gameHelp.addActionListener(event -> {
            boolean wasRunning = gamePanel.pauseRound();
            try {
                showInstructions(frame);
            } finally {
                if (wasRunning) {
                    gamePanel.resumeRound();
                }
            }
        });
        gameInfo.add(gameHelp);

        final JPanel pauseControl = new JPanel();
        final JButton pause = new JButton("Pause");
        pause.addActionListener(event -> {
            if (gamePanel.pauseRound()) {
                pauseMenu.setVisible(true);
            }
        });
        pauseControl.add(pause);

        final JPanel fleet = new JPanel();
        fleet.add(freePlanes);
        final JButton fleetPlane = gamePanel.createFleetButton();
        fleetPlane.setPreferredSize(new Dimension(HUD_BUTTON_SIZE, HUD_BUTTON_SIZE));
        fleet.add(fleetPlane);
        final JComponent routeColors = gamePanel.getRouteColorStrip();
        final JComponent planeDragPreview = gamePanel.getPlaneDragPreview();

        sizeButton(pause, 104, HUD_BUTTON_SIZE, 1.0);
        sizeButton(gameHelp, HUD_BUTTON_SIZE, HUD_BUTTON_SIZE, 1.0);
        pause.setFont(pause.getFont().deriveFont(Font.BOLD, 20f));
        gameHelp.setFont(gameHelp.getFont().deriveFont(Font.BOLD, HUD_ICON_FONT_SIZE));

        freePlanes.setFont(freePlanes.getFont().deriveFont(Font.BOLD, HUD_TEXT_FONT_SIZE));
        delivered.setFont(delivered.getFont().deriveFont(Font.BOLD, HUD_TEXT_FONT_SIZE));

        // Layer the controls over the board and register the cards
        final JLayeredPane layers = new JLayeredPane() {
            @Override
            public Dimension getPreferredSize() {
                return gamePanel.getPreferredSize();
            }

            @Override
            public void doLayout() {
                gamePanel.setBounds(0, 0, getWidth(), getHeight());
                planeDragPreview.setBounds(0, 0, getWidth(), getHeight());

                final Dimension clockSize = gameInfo.getPreferredSize();
                gameInfo.setBounds(
                        getWidth() - clockSize.width - 16, 16, clockSize.width, clockSize.height);

                final Dimension pauseSize = pauseControl.getPreferredSize();
                pauseControl.setBounds(16, 16, pauseSize.width, pauseSize.height);

                final Dimension menuSize = pauseMenu.getPreferredSize();
                pauseMenu.setBounds(getWidth() - menuSize.width - 16, 32 + clockSize.height,
                        menuSize.width, menuSize.height);

                final Dimension fleetSize = fleet.getPreferredSize();
                fleet.setBounds((getWidth() - fleetSize.width) / 2,
                        getHeight() - fleetSize.height - 16, fleetSize.width, fleetSize.height);

                final Dimension colorsSize = routeColors.getPreferredSize();
                int colorsX = getWidth() - colorsSize.width - 16;
                int colorsY = getHeight() - colorsSize.height - 16;
                if (colorsX < fleet.getX() + fleet.getWidth()) {
                    colorsY = fleet.getY() - colorsSize.height - 8;
                }
                routeColors.setBounds(colorsX, colorsY, colorsSize.width, colorsSize.height);
            }
        };

        layers.add(gamePanel, JLayeredPane.DEFAULT_LAYER);
        layers.add(gameInfo, JLayeredPane.PALETTE_LAYER);
        layers.add(pauseControl, JLayeredPane.PALETTE_LAYER);
        layers.add(fleet, JLayeredPane.PALETTE_LAYER);
        layers.add(routeColors, JLayeredPane.PALETTE_LAYER);
        layers.add(pauseMenu, JLayeredPane.MODAL_LAYER);
        layers.add(planeDragPreview, JLayeredPane.DRAG_LAYER);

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

    private boolean confirmReplaceRound(JFrame frame, GamePanel gamePanel) {
        return !gamePanel.hasSuspendedRound()
                || JOptionPane.showConfirmDialog(frame, "Replace the paused round?",
                           "Replace Round", JOptionPane.YES_NO_OPTION)
                == JOptionPane.YES_OPTION;
    }

    private JFileChooser airMapPicker() {
        JFileChooser picker = new JFileChooser();
        picker.setFileFilter(new FileNameExtensionFilter("Airways Game Map (*.airmap)", "airmap"));
        picker.setAcceptAllFileFilterUsed(false);
        return picker;
    }

    private void saveGame(JFrame frame, GamePanel gamePanel) {
        if (!gamePanel.isPaused()) {
            return;
        }
        JFileChooser picker = airMapPicker();
        if (picker.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path path = picker.getSelectedFile().toPath();
        String name = path.getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".airmap")) {
            path = path.resolveSibling(name + ".airmap");
        }
        if (Files.exists(path)
                && JOptionPane.showConfirmDialog(frame, "Replace " + path.getFileName() + "?",
                           "Overwrite Save", JOptionPane.YES_NO_OPTION)
                        != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            AirMap.write(path, gamePanel.captureRound());
        } catch (IOException e) {
            showFileError(frame, "Couldn't save game", e);
        }
    }

    private void showFileError(JFrame frame, String title, IOException error) {
        JOptionPane.showMessageDialog(frame, error.getMessage(), title, JOptionPane.ERROR_MESSAGE);
    }

    private void showInstructions(JFrame frame) {
        String instructions = """
            Welcome to Mini Airways!
            The goal is simple: deliver as many passengers for as long as possible without any \
            airports overcrowding.
            Passengers accumulate over time, and as the game goes on, new airports will also appear.
            Passengers arrive more frequently as the round goes on.
            You have a limited number of planes to allocate across your routes, so use them wisely!

            Here are the tools you get.
            - Route building: Drag from one airport to another to create a route
            - Route editing: Click a route to select it. The little end handles that appear can \
            be used to extend it, or click the red x above a stop to remove that stop.
                - You can make loops! Planes on looping routes only fly in one direction, \
            instead of flipping at endpoints.
            - Fleet: A new route gets a plane automatically if one is free.
                - Earn one extra plane each minute for the first four minutes.
                - Drag the plane button at the bottom onto a route to add a plane at the nearest \
            stop.
                - Drag a flying plane back onto the fleet button to recall it after landing.
                - A gray fleet button has no free planes, but can still accept recalls.
            - Pause: Stop the clock while you edit routes or drag planes. Use the side panel to \
            resume, save, or go home.
            - Saved games: Resume a paused round or load an .airmap file from the home screen.
            - Route colors: Bright dots show routes in use. Muted dots show available colors.
              You can have up to six routes at once.
            """;

        Dimension window = frame.getContentPane().getSize();
        double scale = uiScale(window.width, window.height);
        JTextArea text = new JTextArea(instructions);
        text.setFont(new JLabel().getFont().deriveFont(INSTRUCTIONS_FONT_SIZE * (float) scale));
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setMargin(new Insets(12, 14, 12, 14));
        text.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(text);
        scroll.setPreferredSize(new Dimension(
                (int) Math.min(720 * scale, window.width * 0.78),
                (int) Math.min(430 * scale, window.height * 0.68)));
        JOptionPane.showMessageDialog(
                frame, scroll, "How to Play", JOptionPane.INFORMATION_MESSAGE);
    }

    private double uiScale(int width, int height) {
        double fit = Math.min(
                width / (double) REFERENCE_WIDTH, height / (double) REFERENCE_HEIGHT);
        return Math.max(0.85, Math.min(1.25, fit));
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
        final BufferedReader mapReader =
                new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        if (!mapReader.readLine().equals("normX,normY,opensAtSeconds")) {
            throw new IOException("Malformed CSV header");
        }

        final ArrayList<AirportSpec> parsed = new ArrayList<>();
        int lineCounter = 1; // for displaying errors in formatting
        String line = mapReader.readLine();
        try {
            while (line != null) {
                final String[] fields =
                        line.split(",", -1); // use -1 to always grab every part (even empty)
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
        Dimension size =
                new Dimension((int) Math.round(width * scale), (int) Math.round(height * scale));

        button.setPreferredSize(size);
        button.setMaximumSize(size);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setFont(button.getFont().deriveFont((float) (16 * scale)));
    }
}
