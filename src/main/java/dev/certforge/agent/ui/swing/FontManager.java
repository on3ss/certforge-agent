package dev.certforge.agent.ui.swing;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.util.Map;

public final class FontManager {

    private static final Map<String, Font> FONTS =
            new java.util.HashMap<>();

    private FontManager() {}

    public static void initialize() {
        load("regular", "/fonts/Poppins-Regular.ttf");
        load("medium", "/fonts/Poppins-Medium.ttf");
        load("semibold", "/fonts/Poppins-SemiBold.ttf");
        load("bold", "/fonts/Poppins-Bold.ttf");
    }

    private static void load(String name, String resource) {
        try (InputStream stream =
                     FontManager.class.getResourceAsStream(resource)) {

            if (stream == null) {
                throw new IllegalStateException(
                        "Missing font resource: " + resource
                );
            }

            Font font = Font.createFont(Font.TRUETYPE_FONT, stream);

            GraphicsEnvironment
                    .getLocalGraphicsEnvironment()
                    .registerFont(font);

            FONTS.put(name, font);

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Unable to load font: " + resource, e
            );
        }
    }

    public static Font regular(float size) {
        return FONTS.get("regular").deriveFont(size);
    }

    public static Font medium(float size) {
        return FONTS.get("medium").deriveFont(size);
    }

    public static Font semiBold(float size) {
        return FONTS.get("semibold").deriveFont(size);
    }

    public static Font bold(float size) {
        return FONTS.get("bold").deriveFont(size);
    }
}