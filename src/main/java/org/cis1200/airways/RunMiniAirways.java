package org.cis1200.airways;

import java.awt.*;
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
        
        // main playing area
        final GamePanel gamePanel = new GamePanel(status, freePlanes, delivered);
        frame.add(gamePanel, BorderLayout.CENTER);

        // TODO: make look nice
        // TODO: edit Swing "Look & Feel"
        JButton play = new JButton("Play Demo");
        play.addActionListener(event -> {
            screens.show(cards, "game");
            gamePanel.setupDemoGame();
        });

        home.add(play);
        
        JPanel gameInfo = new JPanel();

        gameInfo.add(delivered);

        JPanel backArrow = new JPanel();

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
        cards.add(layers, "game");
        frame.add(cards, BorderLayout.CENTER);

        // put the frame on the screen
        frame.pack();
        frame.setExtendedState(frame.getExtendedState() | JFrame.MAXIMIZED_BOTH);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }
}