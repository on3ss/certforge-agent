package dev.certforge.agent.ui.swing;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Shared visual tokens and component styles for the Swing interface. */
public final class SwingDesignSystem {
    public static final int SPACE_1 = 4;
    public static final int SPACE_2 = 8;
    public static final int SPACE_3 = 12;
    public static final int SPACE_4 = 16;
    public static final int SPACE_5 = 24;
    public static final int SPACE_6 = 32;
    public static final int RADIUS = 12;
    public static final float FONT_BODY = 13f;
    public static final float FONT_DETAIL = 12f;
    public static final float FONT_LABEL = 11f;
    public static final float FONT_HEADING = 15f;
    public static final float FONT_INPUT = 14f;
    public static final float FONT_TITLE = 20f;

    private SwingDesignSystem() { }

    public static Color color(String key, Color fallback) {
        Color color = UIManager.getColor(key);
        return color == null ? fallback : color;
    }

    public static Color secondaryText() {
        return color("Label.disabledForeground", color("Label.foreground", Color.GRAY));
    }

    public static Color cardSurface() {
        Color base = color("Panel.background", new Color(60, 63, 65));
        boolean dark = luminance(base) < 128;
        return blend(base, dark ? Color.WHITE : Color.BLACK, dark ? 0.07f : 0.04f);
    }

    public static Color borderColor() {
        return color("Component.borderColor", color("Separator.foreground", Color.GRAY));
    }

    public static Border cardBorder(int padding) {
        return BorderFactory.createCompoundBorder(
                new FlatRoundedBorder(borderColor(), RADIUS),
                new EmptyBorder(padding, padding, padding, padding));
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FontManager.semiBold(FONT_TITLE));
        label.setForeground(color("Label.foreground", Color.BLACK));
        return label;
    }

    public static JLabel body(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FontManager.regular(FONT_BODY));
        label.setForeground(color("Label.foreground", Color.BLACK));
        return label;
    }

    public static JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(FontManager.semiBold(FONT_BODY));
        button.putClientProperty("JButton.buttonType", "default");
        return button;
    }

    public static JButton secondaryButton(String text) {
        JButton button = new JButton(text);
        button.setFont(FontManager.medium(FONT_BODY));
        return button;
    }

    private static Color blend(Color base, Color overlay, float ratio) {
        float inverse = 1f - ratio;
        return new Color(
                Math.round(base.getRed() * inverse + overlay.getRed() * ratio),
                Math.round(base.getGreen() * inverse + overlay.getGreen() * ratio),
                Math.round(base.getBlue() * inverse + overlay.getBlue() * ratio));
    }

    private static double luminance(Color color) {
        return 0.299 * color.getRed() + 0.587 * color.getGreen()
                + 0.114 * color.getBlue();
    }
}
