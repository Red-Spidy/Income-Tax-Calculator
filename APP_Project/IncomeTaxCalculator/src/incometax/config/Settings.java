package incometax.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Secrets and local settings (database login, Gemini key), read from a {@code .env} file.
 * The file is looked for in the folder the app is started from and then in each parent folder,
 * so it can sit at the repository root. A real environment variable with the same name wins.
 * Copy {@code .env.example} to {@code .env} to get started; {@code .env} is gitignored.
 */
public final class Settings {
    private static final Path DOT_ENV = findDotEnv(Path.of("").toAbsolutePath());
    private static final Map<String, String> VALUES = load(DOT_ENV);

    private Settings() {
    }

    /** The environment variable if set, otherwise the .env value; null when neither is set or both are blank. */
    public static String get(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) value = VALUES.get(name);
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Where the .env file was found, for error messages; null when there is none. */
    public static Path dotEnvFile() {
        return DOT_ENV;
    }

    /** The nearest .env file in {@code start} or a folder above it, or null. */
    static Path findDotEnv(Path start) {
        for (Path dir = start; dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(".env");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    private static Map<String, String> load(Path file) {
        if (file == null) return Map.of();
        try {
            return parse(Files.readAllLines(file));
        } catch (IOException e) {
            System.err.println("Could not read " + file + ": " + e.getMessage());
            return Map.of();
        }
    }

    /**
     * Reads KEY=VALUE lines. Blank lines, # comments and lines without '=' are skipped; an
     * "export " prefix is allowed; quoted values keep everything inside the quotes; in unquoted
     * values, " #" starts a comment.
     */
    static Map<String, String> parse(List<String> lines) {
        Map<String, String> values = new HashMap<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("export ")) line = line.substring("export ".length()).strip();
            int equals = line.indexOf('=');
            if (equals <= 0) continue;
            String key = line.substring(0, equals).strip();
            String value = line.substring(equals + 1).strip();
            boolean quoted = value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                    || value.startsWith("'") && value.endsWith("'"));
            if (quoted) {
                value = value.substring(1, value.length() - 1);
            } else {
                int comment = value.indexOf(" #");
                if (comment >= 0) value = value.substring(0, comment).strip();
            }
            values.put(key, value);
        }
        return values;
    }
}
