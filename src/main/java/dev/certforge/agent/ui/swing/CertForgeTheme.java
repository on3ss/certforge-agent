
package dev.certforge.agent.ui.swing;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;

import javax.swing.*;
import java.awt.*;

public final class CertForgeTheme {

    private CertForgeTheme() {}

    public static void initialize() {

        String preference = System.getProperty(
                "certforge.theme", "system"
        ).toLowerCase();

        boolean installed = switch (preference) {
            case "dark" -> FlatDarculaLaf.setup();
            case "light", "system" -> FlatIntelliJLaf.setup();
            default -> throw new IllegalArgumentException(
                    "Unsupported theme: " + preference
            );
        };

        if (!installed) {
            throw new IllegalStateException(
                    "Unable to initialize FlatLaf"
            );
        }

        configureAppearance();
    }

    private static void configureAppearance() {

        FontManager.initialize();

        Font regular = FontManager.regular(13f);
        Font medium = FontManager.medium(13f);
        Font semiBold = FontManager.semiBold(13f);

        UIManager.put("defaultFont", regular);

        UIManager.put("Label.font", regular);
        UIManager.put("Button.font", medium);
        UIManager.put("TextField.font", regular);
        UIManager.put("PasswordField.font", regular);
        UIManager.put("TextArea.font", regular);
        UIManager.put("ComboBox.font", regular);
        UIManager.put("List.font", regular);

        UIManager.put("Table.font", regular);
        UIManager.put("TableHeader.font", semiBold);

        UIManager.put("OptionPane.messageFont", regular);
        UIManager.put("OptionPane.buttonFont", medium);

        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
    }
}
