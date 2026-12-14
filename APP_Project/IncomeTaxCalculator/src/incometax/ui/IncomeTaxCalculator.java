package incometax.ui;

import incometax.db.TaxRecordRepository;
import incometax.tax.Regime;
import incometax.tax.TaxCalculator;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.awt.event.*;

public class IncomeTaxCalculator extends JFrame {
    JTextField nameField, incomeField, taxField;
    JButton calculateButton, saveButton, backButton, showRecordsButton;
    Regime regime;
    private final TaxRecordRepository repository;

    public IncomeTaxCalculator(Regime regime) {
        this.regime = regime;
        this.repository = new TaxRecordRepository(regime);
        String title = "Income Tax Calculator - " + regime.displayName() + " Regime (" + TaxCalculator.FINANCIAL_YEAR + ")";
        setTitle(title);
        setSize(500, 400);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        // Title label at the top
        JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 20));
        add(titleLabel, BorderLayout.NORTH);

        // Main form panel with GridBagLayout
        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Name label and field
        gbc.gridx = 0;
        gbc.gridy = 0;
        formPanel.add(new JLabel("Name:"), gbc);
        gbc.gridx = 1;
        nameField = new JTextField(20);
        formPanel.add(nameField, gbc);

        // Income label and field
        gbc.gridx = 0;
        gbc.gridy = 1;
        formPanel.add(new JLabel("Gross annual salary (₹):"), gbc);
        gbc.gridx = 1;
        incomeField = new JTextField(20);
        formPanel.add(incomeField, gbc);

        // Tax label and field
        gbc.gridx = 0;
        gbc.gridy = 2;
        formPanel.add(new JLabel("Tax incl. cess (₹):"), gbc);
        gbc.gridx = 1;
        taxField = new JTextField(20);
        taxField.setEditable(false);
        formPanel.add(taxField, gbc);

        add(formPanel, BorderLayout.CENTER);

        // Button panel with BoxLayout for responsiveness
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.X_AXIS));
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        calculateButton = new JButton("Calculate Tax");
        saveButton = new JButton("Save to DB");
        saveButton.setEnabled(false);

        backButton = new JButton("Back");
        showRecordsButton = new JButton("Show Records");

        buttonPanel.add(backButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(10, 0)));
        buttonPanel.add(calculateButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(10, 0)));
        buttonPanel.add(saveButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(10, 0)));
        buttonPanel.add(showRecordsButton);

        add(buttonPanel, BorderLayout.SOUTH);

        // Action listeners
        calculateButton.addActionListener(e -> calculateTax());
        saveButton.addActionListener(e -> saveToDatabase());
        backButton.addActionListener(e -> goBack());
        showRecordsButton.addActionListener(e -> showRecords());

        // Component listener for responsiveness
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                adjustComponentSizes();
            }
        });
    }

    private void calculateTax() {
        try {
            double income = Double.parseDouble(incomeField.getText());
            double tax = TaxCalculator.calculateTax(regime, income);
            taxField.setText(String.format("%.2f", tax));
            saveButton.setEnabled(true);
        } catch (IllegalArgumentException ex) { // includes NumberFormatException
            JOptionPane.showMessageDialog(this, "Please enter a valid, non-negative income.");
        }
    }

    private void saveToDatabase() {
        try {
            boolean saved = repository.insert(
                    nameField.getText(),
                    Double.parseDouble(incomeField.getText()),
                    Double.parseDouble(taxField.getText()));
            if (saved) JOptionPane.showMessageDialog(this, "Data saved successfully!");
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Error saving data: " + ex.getMessage());
        }
    }

    private void showRecords() {
        new RecordsDisplayWindow(regime).setVisible(true);
    }

    private void goBack() {
        new WelcomePage().setVisible(true);
        dispose();
    }

    private void adjustComponentSizes() {
        // Optional: Here, any resizing behavior for specific components can be added
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new WelcomePage().setVisible(true));
    }
}
