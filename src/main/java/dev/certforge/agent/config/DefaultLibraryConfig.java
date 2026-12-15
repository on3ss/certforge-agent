
package dev.certforge.agent.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import static java.nio.file.Files.isRegularFile;

public class DefaultLibraryConfig implements LibraryConfig {

    private static final String ENV_VARIABLE = "CERTFORGE_PKCS11_LIBS";
    private static final String PROPERTY_KEY = "pkcs11.libraries";
    private static final String CONFIG_DIRECTORY = "CertForge";
    private static final String CONFIG_FILE = "agent.properties";

    @Override
    public List<String> libraries() {

        // 1. Environment variable
        List<String> environmentLibraries =
                parse(System.getenv(ENV_VARIABLE));

        if (!environmentLibraries.isEmpty()) {
            return environmentLibraries;
        }

        // 2. User configuration file
        List<String> configuredLibraries = loadProperties();

        if (!configuredLibraries.isEmpty()) {
            return configuredLibraries;
        }

        // 3. Built-in vendor defaults
        return defaultLibraries();
    }

    private List<String> loadProperties() {

        String appData = System.getenv("APPDATA");

        if (appData == null || appData.isBlank()) {
            return List.of();
        }

        Path configFile = Path.of(
                appData,
                CONFIG_DIRECTORY,
                CONFIG_FILE
        );

        if (!isRegularFile(configFile)) {
            return List.of();
        }

        Properties properties = new Properties();

        try (var input = java.nio.file.Files.newInputStream(configFile)) {
            properties.load(input);
        } catch (Exception e) {
            return List.of();
        }

        return parse(properties.getProperty(PROPERTY_KEY));
    }

    private List<String> defaultLibraries() {

        String windowsDirectory = System.getenv("WINDIR");

        if (windowsDirectory == null || windowsDirectory.isBlank()) {
            windowsDirectory = "C:\\Windows";
        }

        boolean is64Bit = is64BitJvm();

        String systemDirectory = is64Bit
                ? "System32"
                : "SysWOW64";

        String programFiles = is64Bit
                ? System.getenv("ProgramFiles")
                : System.getenv("ProgramFiles(x86)");

        if (programFiles == null || programFiles.isBlank()) {
            programFiles = is64Bit
                    ? "C:\\Program Files"
                    : "C:\\Program Files (x86)";
        }

        List<String> defaults = createDefaults(windowsDirectory, systemDirectory, programFiles);

        return deduplicate(defaults);
    }

    private static List<String> createDefaults(String windowsDirectory, String systemDirectory, String programFiles) {
        List<String> defaults = new ArrayList<>();

        // SafeNet / Thales eToken PKCS#11 middleware.
        defaults.add(
                Path.of(
                        windowsDirectory,
                        systemDirectory,
                        "eTPKCS11.dll"
                ).toString()
        );

        // OpenSC PKCS#11 module.
        defaults.add(
                Path.of(
                        programFiles,
                        "OpenSC Project",
                        "OpenSC",
                        "pkcs11",
                        "opensc-pkcs11.dll"
                ).toString()
        );
        return defaults;
    }

    private boolean is64BitJvm() {
        return "64".equals(System.getProperty("sun.arch.data.model"))
                || System.getProperty("os.arch", "").contains("64");
    }

    private List<String> parse(String value) {

        if (value == null || value.isBlank()) {
            return List.of();
        }

        return deduplicate(
                Stream.of(value.split(";"))
                        .map(String::trim)
                        .filter(path -> !path.isBlank())
                        .toList()
        );
    }

    private List<String> deduplicate(List<String> paths) {
        return List.copyOf(new LinkedHashSet<>(paths));
    }
}
