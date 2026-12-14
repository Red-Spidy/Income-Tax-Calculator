package incometax.db;

import incometax.config.Settings;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Database connection settings: TAXDB_URL, TAXDB_USER and TAXDB_PASSWORD from the .env file. */
public final class DatabaseConfig {
    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(setting("TAXDB_URL"), setting("TAXDB_USER"), setting("TAXDB_PASSWORD"));
    }

    private static String setting(String name) throws SQLException {
        String value = Settings.get(name);
        if (value == null) {
            throw new SQLException("Database setting " + name + " is missing. Copy .env.example to .env "
                    + "at the project root and fill it in, or set the " + name + " environment variable.");
        }
        return value;
    }
}
