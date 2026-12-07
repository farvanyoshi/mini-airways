package org.cis1200.airways;

import java.awt.*;
import java.awt.event.WindowEvent;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.NoSuchFileException;

import javax.swing.*;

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

        defaultMap.addActionListener(event -> {
            MapDefinition gameMap = loadDefaultMap();
            screens.show(cards, "game");
            gamePanel.startNewGame(gameMap);
        });

        customMap.addActionListener(event -> {
            try {
                MapDefinition gameMap = loadCustomMap();
            } catch (NoSuchFileException e) {
                // tell the user that no file was chosen in a pop up
                return;
            }
            screens.show(cards, "game");
            gamePanel.startNewGame(gameMap);
        });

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

    private MapDefinition loadMap(InputStream input) {
        InputStreamReader mapReader = new InputStreamReader(input);
        // need parser dependency cuz i aint parsing json by hand

        // who is JSON
        gson.fromJson(mapReader, MapDefinition.class)
    }
}
