package com.notation;

import com.notation.font.BravuraProvider;
import com.notation.model.Score;
import com.notation.model.Staff;
import com.notation.model.TimeSignature;
import com.notation.ui.MainFrame;

import javax.swing.*;

public class App {

    public static void main(String[] args) {
        // Use system look and feel for native appearance
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // Fall back to default L&F
        }

        SwingUtilities.invokeLater(() -> {
            // Initialize the Bravura music font
            BravuraProvider.initialize();

            // Create the score with one treble clef staff (Piano R.H.) and one measure
            Score score = new Score();
            score.addStaff(Staff.ClefType.TREBLE, new TimeSignature(4, 4));
            score.getPrimaryStaff().setInstrumentName("Piano R.H.");

            // Create and show the main window
            MainFrame frame = new MainFrame(score);
            frame.setVisible(true);
        });
    }
}
