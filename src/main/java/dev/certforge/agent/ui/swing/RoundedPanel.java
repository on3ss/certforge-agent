
package dev.certforge.agent.ui.swing;

import javax.swing.JPanel;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class RoundedPanel extends JPanel {

    private final int radius;

    public RoundedPanel(java.awt.LayoutManager layout, int radius) {
        super(layout);
        this.radius = radius;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();

        g.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        g.setColor(getBackground());
        g.fillRoundRect(
                0, 0,
                getWidth() - 1,
                getHeight() - 1,
                radius,
                radius
        );

        g.dispose();

        super.paintComponent(graphics);
    }
}
