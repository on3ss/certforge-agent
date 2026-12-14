package dev.certforge.agent.ui.swing;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.UIManager;
import java.awt.Font;

public final class CertForgeTheme {

    private CertForgeTheme() {
    }

    public static void initialize() {

        String theme = System.getProperty(
                "certforge.theme", "system"
        );

        boolean dark = switch (theme.toLowerCase()) {
            case "dark" -> true;
            case "light" -> false;
            default -> isSystemDark();
        };

        boolean installed = dark
                ? FlatDarkLaf.setup()
                : FlatLightLaf.setup();

        if (!installed) {
            throw new IllegalStateException(
                    "Unable to initialize FlatLaf"
            );
        }

        FontManager.initialize();

        Font regular = FontManager.regular(13f);
        Font medium = FontManager.medium(13f);
        Font semiBold = FontManager.semiBold(13f);
        Font bold = FontManager.bold(15f);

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
        UIManager.put("OptionPane.titleFont", bold);
    }

    private static boolean isSystemDark() {
        return "dark".equalsIgnoreCase(
                System.getProperty("certforge.systemTheme", "light")
        );
    }
}