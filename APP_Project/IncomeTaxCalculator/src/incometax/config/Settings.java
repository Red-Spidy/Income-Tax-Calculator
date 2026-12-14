package incometax.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Local settings read from a properties file on the classpath, where an environment variable
 * with the given name overrides the file. Used for the database and the Gemini settings.
 */
public final class Settings {
    private final String resource;
    private final Properties properties;

    private Settings(String resource, Properties properties) {
        this.resource = resource;
        this.properties = properties;
    }

    /** Loads e.g. "/db.properties"; a missing file just means no values from the file. */
    public static Settings load(String resource) {
        Properties properties = new Properties();
        try (InputStream in = Settings.class.getResourceAsStream(resource)) {
            if (in != null) properties.load(in);
        } catch (IOException e) {
            System.err.println("Could not read " + resource + ": " + e.getMessage());
        }
        return new Settings(resource, properties);
    }

    /** The environment variable if set, otherwise the file's value; null when neither is set or both are blank. */
    public String get(String envName, String propertyName) {
        String value = System.getenv(envName);
        if (value == null || value.isBlank()) value = properties.getProperty(propertyName);
        return value == null || value.isBlank() ? null : value.trim();
    }

    public String resource() {
        return resource;
    }
}
