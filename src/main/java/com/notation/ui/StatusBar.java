package com.notation.ui;

import com.notation.model.Accidental;
import com.notation.model.Duration;
import com.notation.rendering.RenderContext;

import javax.swing.*;
import java.awt.*;

public class StatusBar extends JPanel {

    private final JLabel infoLabel;
    private final JLabel modeLabel;

    public StatusBar() {
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(0, 28));
        setBackground(RenderContext.TOOLBAR_BG);
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, RenderContext.TOOLBAR_BORDER));

        infoLabel = new JLabel("  Ready");
        infoLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        infoLabel.setForeground(new Color(100, 100, 100));
        add(infoLabel, BorderLayout.WEST);

        modeLabel = new JLabel("Quarter Note  ");
        modeLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        modeLabel.setForeground(new Color(100, 100, 100));
        modeLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        add(modeLabel, BorderLayout.EAST);
    }

    public void updateInfo(String info) {
        infoLabel.setText("  " + info);
    }

    public void updateMode(Duration duration, boolean tieMode, boolean restMode, Accidental accidental) {
        StringBuilder sb = new StringBuilder();
        sb.append(duration.getDisplayName()).append(" Note");
        if (restMode) sb.append(" | Rest Mode");
        if (tieMode) sb.append(" | Tie Mode");
        if (accidental != Accidental.NONE) {
            sb.append(" | ").append(accidental.name().charAt(0))
                    .append(accidental.name().substring(1).toLowerCase());
        }
        sb.append("  ");
        modeLabel.setText(sb.toString());
    }
}
