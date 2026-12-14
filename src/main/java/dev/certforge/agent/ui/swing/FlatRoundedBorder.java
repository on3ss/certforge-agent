
package dev.certforge.agent.ui.swing;

import javax.swing.border.AbstractBorder;
import java.awt.*;

public final class FlatRoundedBorder extends AbstractBorder {

    private final Color color;
    private final int radius;

    public FlatRoundedBorder(Color color, int radius) {
        this.color = color;
        this.radius = radius;
    }

    @Override
    public void paintBorder(
            Component component,
            Graphics graphics,
            int x,
            int y,
            int width,
            int height
    ) {
        Graphics2D g2 = (Graphics2D) graphics.create();

        try {
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g2.setColor(color);
            g2.setStroke(new BasicStroke(1f));

            g2.drawRoundRect(
                    x,
                    y,
                    width - 1,
                    height - 1,
                    radius,
                    radius
            );
        } finally {
            g2.dispose();
        }
    }

    @Override
    public Insets getBorderInsets(Component component) {
        return new Insets(1, 1, 1, 1);
    }

    @Override
    public Insets getBorderInsets(
            Component component,
            Insets insets
    ) {
        insets.set(1, 1, 1, 1);
        return insets;
    }
}
