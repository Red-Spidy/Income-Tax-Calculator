package incometax.db;

import incometax.tax.Regime;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes saved calculations for one regime. The table name comes from the
 * {@link Regime} enum (never from user input), so building SQL with it is safe.
 */
public class TaxRecordRepository {
    private final String table;

    public TaxRecordRepository(Regime regime) {
        this.table = regime.tableName();
    }

    public boolean insert(String name, double income, double tax) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO " + table + " (name, income, tax) VALUES (?, ?, ?)")) {
            stmt.setString(1, name);
            stmt.setDouble(2, income);
            stmt.setDouble(3, tax);
            return stmt.executeUpdate() > 0;
        }
    }

    public List<TaxRecord> findAll() throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT id, name, income, tax FROM " + table + " ORDER BY id");
             ResultSet rs = stmt.executeQuery()) {
            List<TaxRecord> records = new ArrayList<>();
            while (rs.next()) {
                records.add(new TaxRecord(
                        rs.getInt("id"), rs.getString("name"), rs.getDouble("income"), rs.getDouble("tax")));
            }
            return records;
        }
    }

    public boolean update(int id, String name, double income, double tax) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE " + table + " SET name = ?, income = ?, tax = ? WHERE id = ?")) {
            stmt.setString(1, name);
            stmt.setDouble(2, income);
            stmt.setDouble(3, tax);
            stmt.setInt(4, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM " + table + " WHERE id = ?")) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public void deleteAll() throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM " + table)) {
            stmt.executeUpdate();
        }
    }
}
