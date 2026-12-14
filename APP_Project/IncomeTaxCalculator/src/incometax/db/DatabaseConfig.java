package incometax.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Database connection settings, read from {@code db.properties} on the classpath
 * (copy {@code resources/db.properties.example} to {@code resources/db.properties}).
 * Environment variables TAXDB_URL, TAXDB_USER and TAXDB_PASSWORD override the file.
 */
public final class DatabaseConfig {
    private static final String PROPERTIES_FILE = "/db.properties";
    private static final Properties FILE_SETTINGS = loadFileSettings();

    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                setting("TAXDB_URL", "db.url"),
                setting("TAXDB_USER", "db.user"),
                setting("TAXDB_PASSWORD", "db.password"));
    }

    private static String setting(String envName, String propertyName) throws SQLException {
        String value = System.getenv(envName);
        if (value == null) value = FILE_SETTINGS.getProperty(propertyName);
        if (value == null) {
            throw new SQLException("Database setting '" + propertyName + "' is missing. Copy "
                    + "resources/db.properties.example to resources/db.properties and fill it in, "
                    + "or set the " + envName + " environment variable.");
        }
        return value;
    }

    private static Properties loadFileSettings() {
        Properties properties = new Properties();
        try (InputStream in = DatabaseConfig.class.getResourceAsStream(PROPERTIES_FILE)) {
            if (in != null) properties.load(in);
        } catch (IOException e) {
            System.err.println("Could not read " + PROPERTIES_FILE + ": " + e.getMessage());
        }
        return properties;
    }
}
