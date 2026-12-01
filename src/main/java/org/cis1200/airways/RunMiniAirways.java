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
        frame.setLocation(300, 300);

        // status
        final JLabel status = new JLabel("Running...");

        // main playing area
        final GamePanel gamePanel = new GamePanel(status);
        frame.add(gamePanel, BorderLayout.CENTER);


        // put the frame on the screen
        frame.pack();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        gamePanel.setupDemoGame();
    }
}