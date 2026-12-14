package incometax.db;

import incometax.tax.IncomeProfile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Saves and loads named income profiles in the income_profile table (stored as JSON). */
public class IncomeProfileRepository {

    /** A saved profile as listed for the user to pick from. */
    public record Summary(int id, String name, String updatedAt) {
        @Override
        public String toString() {
            return name + "  (saved " + updatedAt + ")";
        }
    }

    /** Inserts a new profile when id is null, otherwise updates it. Returns the profile's id. */
    public int save(Integer id, String name, IncomeProfile profile) throws SQLException {
        String json = ProfileJson.toJson(profile);
        try (Connection conn = DatabaseConfig.getConnection()) {
            if (id != null) {
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE income_profile SET name = ?, profile = ? WHERE id = ?")) {
                    stmt.setString(1, name);
                    stmt.setString(2, json);
                    stmt.setInt(3, id);
                    if (stmt.executeUpdate() > 0) return id;
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO income_profile (name, profile) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                stmt.setString(1, name);
                stmt.setString(2, json);
                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    keys.next();
                    return keys.getInt(1);
                }
            }
        }
    }

    public List<Summary> list() throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT id, name, DATE_FORMAT(updated_at, '%d %b %Y %H:%i') AS updated "
                             + "FROM income_profile ORDER BY updated_at DESC");
             ResultSet rs = stmt.executeQuery()) {
            List<Summary> profiles = new ArrayList<>();
            while (rs.next()) profiles.add(new Summary(rs.getInt("id"), rs.getString("name"), rs.getString("updated")));
            return profiles;
        }
    }

    /** The saved profile, or null when there is none with this id. */
    public IncomeProfile load(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT profile FROM income_profile WHERE id = ?")) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? ProfileJson.fromJson(rs.getString("profile")) : null;
            }
        }
    }

    public boolean delete(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM income_profile WHERE id = ?")) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }
}
