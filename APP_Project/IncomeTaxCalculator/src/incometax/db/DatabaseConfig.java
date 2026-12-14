package incometax.db;

import incometax.config.Settings;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Database connection settings, read from {@code db.properties} on the classpath
 * (copy {@code resources/db.properties.example} to {@code resources/db.properties}).
 * Environment variables TAXDB_URL, TAXDB_USER and TAXDB_PASSWORD override the file.
 */
public final class DatabaseConfig {
    private static final Settings SETTINGS = Settings.load("/db.properties");

    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                setting("TAXDB_URL", "db.url"),
                setting("TAXDB_USER", "db.user"),
                setting("TAXDB_PASSWORD", "db.password"));
    }

    private static String setting(String envName, String propertyName) throws SQLException {
        String value = SETTINGS.get(envName, propertyName);
        if (value == null) {
            throw new SQLException("Database setting '" + propertyName + "' is missing. Copy "
                    + "resources/db.properties.example to resources/db.properties and fill it in, "
                    + "or set the " + envName + " environment variable.");
        }
        return value;
    }
}
