
package dev.certforge.agent.ui.swing;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatIntelliJLaf;

import javax.swing.*;
import java.awt.Font;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CertForgeTheme {

    private static final String WINDOWS_THEME_KEY =
            "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";

    private static final Pattern THEME_PATTERN = Pattern.compile(
            "AppsUseLightTheme\\s+REG_DWORD\\s+0x([0-9a-f]+)",
            Pattern.CASE_INSENSITIVE
    );

    private CertForgeTheme() {}

    public static void initialize() {

        String preference = System.getProperty(
                "certforge.theme", "system"
        ).toLowerCase(Locale.ROOT);

        boolean dark = switch (preference) {
            case "dark" -> true;
            case "light" -> false;
            case "system" -> isWindowsDarkMode();
            default -> throw new IllegalArgumentException(
                    "Unsupported theme: " + preference
            );
        };

        boolean installed = dark
                ? FlatDarculaLaf.setup()
                : FlatIntelliJLaf.setup();

        if (!installed) {
            throw new IllegalStateException(
                    "Unable to initialize FlatLaf"
            );
        }

        configureAppearance();
    }

    private static boolean isWindowsDarkMode() {

        if (!System.getProperty("os.name", "")
                .toLowerCase(Locale.ROOT)
                .contains("windows")) {
            return false;
        }

        try {
            Process process = new ProcessBuilder(
                    "reg",
                    "query",
                    WINDOWS_THEME_KEY,
                    "/v",
                    "AppsUseLightTheme"
            ).redirectErrorStream(true).start();

            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }

            if (process.exitValue() != 0) {
                return false;
            }

            String output = new String(
                    process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8
            );

            Matcher matcher = THEME_PATTERN.matcher(output);

            if (!matcher.find()) {
                return false;
            }

            return Integer.parseInt(matcher.group(1), 16) == 0;

        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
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

        UIManager.put("Component.arc", SwingDesignSystem.RADIUS);
        UIManager.put("Button.arc", SwingDesignSystem.RADIUS);
        UIManager.put("TextComponent.arc", SwingDesignSystem.SPACE_2);
    }
}
