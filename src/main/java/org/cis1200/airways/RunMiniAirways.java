package org.cis1200.airways;

import java.awt.*;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.function.Consumer;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Game Main class that specifies the frame and widgets of the GUI
 */
public class RunMiniAirways implements Runnable {
    public void run() {

        // all components live in top level frame?
        final JFrame frame = new JFrame("Top Level Frame");

        final CardLayout screens = new CardLayout();
        JPanel cards = new JPanel(screens);

        final JPanel home = new JPanel();
        
        // status
        final JLabel status = new JLabel("Running...");

        JLabel freePlanes = new JLabel();
        JLabel delivered = new JLabel("Passengers delivered: 0");

        final JPanel chooseMap = new JPanel();
        final JButton defaultMap = new JButton("Default Map");
        final JButton customMap = new JButton("customMap");

        final JPanel loss = new JPanel();
        final JLabel finalScore = new JLabel();
        final JButton playAgain = new JButton("Play Again");
        final JButton returnHome = new JButton("Home");
        returnHome.addActionListener(event -> screens.show(cards, "home"));

        loss.add(finalScore);
        loss.add(playAgain);
        loss.add(returnHome);
        
        // main playing area
        final GamePanel gamePanel = new GamePanel(
            status, freePlanes, delivered,
            score -> {
                finalScore.setText("Final score: " + score);
                screens.show(cards, "gameOver");
            }
        );
        frame.add(gamePanel, BorderLayout.CENTER);

        // you can do this in Ocaml so might as well try it in java
        Consumer<MapSource> setupGame = source -> {
            try {
                MapDefinition map = source.load();
                if (map == null) {
                    return;
                }

                screens.show(cards, "game");
                gamePanel.startNewGame(map);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(
                    frame, e.getMessage(), "Couldn't load map", JOptionPane.ERROR_MESSAGE
                );
            }
        };

        defaultMap.addActionListener(event -> setupGame.accept(this::loadDefaultMap));

        // fun closure to turn 1-arg function into 0-arg
        customMap.addActionListener(event -> setupGame.accept(() -> loadCustomMap(frame)));

        chooseMap.add(defaultMap);
        chooseMap.add(customMap);

        playAgain.addActionListener(event -> {
            screens.show(cards, "chooseMap");
        });

        // TODO: make look nice
        // TODO: edit Swing "Look & Feel"
        JButton play = new JButton("New Game");
        play.addActionListener(event -> screens.show(cards, "chooseMap"));

        home.add(play);
        JButton exit = new JButton("Exit");
        exit.addActionListener(event ->
            frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING))
        );
        home.add(exit);
        
        JPanel gameInfo = new JPanel();

        gameInfo.add(delivered);

        JPanel backArrow = new JPanel();
        JButton back = new JButton("←");
        back.addActionListener(event -> {
            gamePanel.stopGame();
            screens.show(cards, "home");
        });
        backArrow.add(back);

        JPanel fleet = new JPanel();

        JButton unassignPlane = new JButton("- Plane");
        unassignPlane.addActionListener(event -> {
            gamePanel.requestRecallFromSelected();
        });

        JButton assignPlane = new JButton("+ Plane");
        assignPlane.addActionListener(event -> {
            gamePanel.assignPlaneToSelected();
        });

        fleet.add(freePlanes);
        fleet.add(unassignPlane);
        fleet.add(assignPlane);
        
        JLayeredPane layers = new JLayeredPane() {
            @Override 
            public Dimension getPreferredSize() {
                return gamePanel.getPreferredSize();
            }
            
            @Override 
            public void doLayout() {
                gamePanel.setBounds(0, 0, getWidth(), getHeight());
                
                Dimension clockSize = gameInfo.getPreferredSize();
                gameInfo.setBounds(getWidth() - clockSize.width - 16, 16, clockSize.width, clockSize.height);

                Dimension arrowSize = backArrow.getPreferredSize();
                backArrow.setBounds(16, 16, arrowSize.width, arrowSize.height);

                Dimension fleetSize = fleet.getPreferredSize();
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

    // stupid functional thing won't work unless i add this guy
    @FunctionalInterface
    private interface MapSource {
        MapDefinition load() throws IOException;
    }

    private MapDefinition parseMap(InputStream input) throws IOException {
        BufferedReader mapReader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        if (!mapReader.readLine().equals("normX,normY,opensAtSeconds")) {
            throw new IOException("Malformed CSV header");
        }

        ArrayList<AirportSpec> parsed = new ArrayList<>();
        int lineCounter = 1; // for displaying errors in formatting
        String line = mapReader.readLine();
        try {
            while (line != null) {
                String[] fields = line.split(",", -1); // use -1 to always grab every part (even empty)
                if (fields.length != 3) {
                    throw new IOException("Incorrect number of fields on line " + lineCounter);
                }
                double x = Double.parseDouble(fields[0].strip());
                double y = Double.parseDouble(fields[1].strip());
                int opensAtSeconds = Integer.parseInt(fields[2].strip());
                parsed.add(new AirportSpec(x, y, opensAtSeconds));

                line = mapReader.readLine();
                lineCounter++;
            }
        } catch (NumberFormatException e) {
            throw new IOException("Parse error on line " + lineCounter + ": ", e);
        }
        return new MapDefinition(parsed);
    }

    private MapDefinition loadDefaultMap() throws IOException {
        try (InputStream input = RunMiniAirways.class.getResourceAsStream("/default.csv")) {
            if (input == null) {
                throw new IOException("Could not find default.csv");
            }
            return parseMap(input);
        }
    }

    private MapDefinition loadCustomMap(Component parent) throws IOException {
        // i'm guessing that this just uses the underlying os file picker
        JFileChooser filePicker = new JFileChooser();
        filePicker.setFileFilter(new FileNameExtensionFilter("CSV map files (*.csv)", "csv"));
        filePicker.setAcceptAllFileFilterUsed(false);

        if (filePicker.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        Path path = filePicker.getSelectedFile().toPath();
        try (InputStream input = Files.newInputStream(path)) {
            return parseMap(input);
        }
    }
}
