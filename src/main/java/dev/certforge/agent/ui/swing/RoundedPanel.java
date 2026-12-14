package dev.certforge.agent.ui.swing;

import javax.swing.JPanel;
import java.awt.*;

public class RoundedPanel extends JPanel {

    private final int radius;

    public RoundedPanel(LayoutManager layout, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g2 = (Graphics2D) graphics.create();

        try {
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(getBackground());
            g2.fillRoundRect(
                    0, 0,
                    getWidth(),
                    getHeight(),
                    radius,
                    radius
            );
        } finally {
            g2.dispose();
        }

        super.paintComponent(graphics);
    }
}