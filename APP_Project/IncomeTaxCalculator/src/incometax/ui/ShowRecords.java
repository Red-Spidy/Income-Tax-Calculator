package incometax.ui;

import incometax.db.TaxRecord;
import incometax.db.TaxRecordRepository;
import incometax.tax.Regime;
import incometax.tax.TaxCalculator;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

public class ShowRecords extends JFrame {
    private JTable table;
    private DefaultTableModel tableModel;
    private final Regime regime;
    private final TaxRecordRepository repository;

    public ShowRecords(Regime regime) {
        this.regime = regime;
        this.repository = new TaxRecordRepository(regime);
        setTitle("Records - " + regime.displayName() + " Regime");
        setSize(700, 400);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        // Table setup
        tableModel = new DefaultTableModel(new String[]{"ID", "Name", "Income", "Tax"}, 0);
        table = new JTable(tableModel);
        loadRecords();

        // Scroll pane for table
        JScrollPane scrollPane = new JScrollPane(table);
        add(scrollPane, BorderLayout.CENTER);

        // Button panel
        JPanel buttonPanel = new JPanel();
        JButton deleteRecordButton = new JButton("Delete Record");
        JButton deleteAllButton = new JButton("Delete All Records");
        JButton updateRecordButton = new JButton("Update Record");

        buttonPanel.add(deleteRecordButton);
        buttonPanel.add(updateRecordButton);
        add(buttonPanel, BorderLayout.SOUTH);

        // Button actions
        deleteRecordButton.addActionListener(e -> deleteSelectedRecord());
        deleteAllButton.addActionListener(e -> deleteAllRecords());
        updateRecordButton.addActionListener(e -> updateSelectedRecord());
    }

    private void loadRecords() {
        try {
            tableModel.setRowCount(0); // Clear existing rows
            for (TaxRecord record : repository.findAll()) {
                tableModel.addRow(new Object[]{record.id(), record.name(), record.income(), record.tax()});
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error loading records: " + e.getMessage());
        }
    }

    private void deleteSelectedRecord() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a record to delete.");
            return;
        }

        int id = (int) tableModel.getValueAt(selectedRow, 0);

        try {
            if (repository.delete(id)) {
                tableModel.removeRow(selectedRow);
                JOptionPane.showMessageDialog(this, "Record deleted successfully.");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error deleting record: " + e.getMessage());
        }
    }

    private void deleteAllRecords() {
        int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to delete all records?", "Confirm", JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                repository.deleteAll();
                tableModel.setRowCount(0);
                JOptionPane.showMessageDialog(this, "All records deleted successfully.");
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Error deleting all records: " + e.getMessage());
            }
        }
    }

    private void updateSelectedRecord() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a record to update.");
            return;
        }

        int id = (int) tableModel.getValueAt(selectedRow, 0);
        String newName = JOptionPane.showInputDialog(this, "Enter new name:");
        String newIncomeStr = JOptionPane.showInputDialog(this, "Enter new gross annual salary:");

        if (newName == null || newIncomeStr == null || newName.isEmpty() || newIncomeStr.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Invalid input.");
            return;
        }

        try {
            double newIncome = Double.parseDouble(newIncomeStr);
            double newTax = TaxCalculator.calculateTax(regime, newIncome);

            if (repository.update(id, newName, newIncome, newTax)) {
                tableModel.setValueAt(newName, selectedRow, 1);
                tableModel.setValueAt(newIncome, selectedRow, 2);
                tableModel.setValueAt(newTax, selectedRow, 3);
                JOptionPane.showMessageDialog(this, "Record updated successfully.");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error updating record: " + e.getMessage());
        } catch (IllegalArgumentException e) { // includes NumberFormatException
            JOptionPane.showMessageDialog(this, "Please enter a valid, non-negative income.");
        }
    }
}
