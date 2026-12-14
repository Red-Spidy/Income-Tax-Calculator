package incometax.ui;

import incometax.db.TaxRecord;
import incometax.db.TaxRecordRepository;
import incometax.tax.Regime;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;

import java.awt.*;
import java.sql.SQLException;

public class RecordsDisplayWindow extends JFrame {

    public RecordsDisplayWindow(Regime regime) {
        setTitle("Records - " + regime.displayName() + " Regime");
        setSize(400, 300);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());

        // Title label
        JLabel titleLabel = new JLabel("Records - " + regime.displayName() + " Regime", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));
        add(titleLabel, BorderLayout.NORTH);

        // Table to display data
        String[] columns = {"Name", "Income", "Tax"};
        DefaultTableModel model = new DefaultTableModel(columns, 0);
        JTable table = new JTable(model);
        JScrollPane scrollPane = new JScrollPane(table);
        add(scrollPane, BorderLayout.CENTER);

        // Fetch records from database
        fetchRecords(regime, model);
    }

    private void fetchRecords(Regime regime, DefaultTableModel model) {
        try {
            for (TaxRecord record : new TaxRecordRepository(regime).findAll()) {
                model.addRow(new Object[]{record.name(), record.income(), record.tax()});
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error fetching records: " + ex.getMessage());
        }
    }
}
