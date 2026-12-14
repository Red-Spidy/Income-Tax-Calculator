package incometax.ui;

import incometax.db.TaxRecordRepository;
import incometax.tax.Regime;
import incometax.tax.TaxBreakdown;
import incometax.tax.TaxCalculator;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;

/** Works out the tax under both regimes side by side, and saves one of them. */
final class CalculatorPanel extends JPanel {
    private static final String[] ROWS = {
            "Gross salary", "Standard deduction", "Taxable income", "Tax on slabs", "87A rebate",
            "Surcharge", "Cess (4%)", "Total tax", "Effective rate", "Monthly tax"};
    private static final int TOTAL_ROW = 7;
    private static final String EMPTY = "—";

    private final JTextField nameField = new JTextField(16);
    private final JTextField incomeField = new JTextField(12);
    private final JButton calculateButton = new JButton("Calculate");
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"", "New regime", "Old regime"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel verdict = new JLabel(" ");
    private final JRadioButton saveAsNew = new JRadioButton("New regime", true);
    private final JRadioButton saveAsOld = new JRadioButton("Old regime");
    private final JButton saveButton = new JButton("Save");

    private TaxBreakdown newResult;
    private TaxBreakdown oldResult;

    CalculatorPanel() {
        super(new BorderLayout(0, Ui.GAP));
        Ui.padded(this, 16);
        add(header(), BorderLayout.NORTH);
        // Table with the verdict and Save row right below it, all kept at the top of the screen.
        JPanel result = new JPanel(new BorderLayout(0, Ui.GAP));
        result.add(breakdownTable(), BorderLayout.CENTER);
        result.add(footer(), BorderLayout.SOUTH);
        JPanel holder = new JPanel(new BorderLayout());
        holder.add(result, BorderLayout.NORTH);
        add(holder, BorderLayout.CENTER);

        calculateButton.addActionListener(e -> calculate());
        incomeField.addActionListener(e -> calculate());          // Enter in the salary field
        nameField.addActionListener(e -> incomeField.requestFocusInWindow());
        saveButton.addActionListener(e -> save());
        // Editing the salary makes the shown result stale, so it can no longer be saved.
        incomeField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { clearResults(); }
            public void removeUpdate(DocumentEvent e) { clearResults(); }
            public void changedUpdate(DocumentEvent e) { clearResults(); }
        });
        clearResults();
    }

    private JComponent header() {
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Ui.heading("Calculate your tax", 20f);
        JLabel subtitle = new JLabel("Enter your gross annual salary. Both regimes are worked out with "
                + TaxCalculator.FINANCIAL_YEAR + " rules.");
        JPanel inputs = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        inputs.add(new JLabel("Name"));
        inputs.add(nameField);
        inputs.add(Box.createHorizontalStrut(8));
        inputs.add(new JLabel("Gross annual salary (₹)"));
        inputs.add(incomeField);
        inputs.add(calculateButton);
        for (JComponent c : new JComponent[]{title, subtitle, inputs}) c.setAlignmentX(LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        header.add(Box.createVerticalStrut(Ui.GAP));
        header.add(inputs);
        return header;
    }

    private JComponent breakdownTable() {
        JTable table = new JTable(model);
        table.setRowHeight(26);
        table.setRowSelectionAllowed(false);
        table.setFocusable(false);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                super.getTableCellRendererComponent(t, value, selected, focused, row, column);
                setHorizontalAlignment(column == 0 ? LEFT : RIGHT);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                setFont(t.getFont().deriveFont(row == TOTAL_ROW ? Font.BOLD : Font.PLAIN));
                setForeground(row == TOTAL_ROW && column == cheaperColumn() ? Ui.GOOD : t.getForeground());
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);
        // Size the table to its rows so there is no empty band below the last one.
        table.setPreferredScrollableViewportSize(
                new Dimension(table.getPreferredScrollableViewportSize().width, ROWS.length * table.getRowHeight()));
        return new JScrollPane(table);
    }

    private JComponent footer() {
        verdict.setFont(verdict.getFont().deriveFont(Font.BOLD, 15f));
        verdict.setForeground(Ui.GOOD);
        ButtonGroup group = new ButtonGroup();
        group.add(saveAsNew);
        group.add(saveAsOld);
        JPanel saveRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        saveRow.add(new JLabel("Save as:"));
        saveRow.add(saveAsNew);
        saveRow.add(saveAsOld);
        saveRow.add(saveButton);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(verdict, BorderLayout.WEST);
        footer.add(saveRow, BorderLayout.EAST);
        return footer;
    }

    private void calculate() {
        double gross;
        try {
            gross = Ui.parseAmount(incomeField.getText());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Enter your gross annual salary as a number, e.g. 1275000.",
                    "Invalid salary", JOptionPane.WARNING_MESSAGE);
            incomeField.requestFocusInWindow();
            return;
        }
        newResult = TaxCalculator.breakdown(Regime.NEW, gross);
        oldResult = TaxCalculator.breakdown(Regime.OLD, gross);
        fillColumn(1, newResult);
        fillColumn(2, oldResult);

        double saving = oldResult.totalTax() - newResult.totalTax();
        if (Math.abs(saving) < 0.5) {
            verdict.setText("Both regimes cost the same");
        } else {
            verdict.setText((saving > 0 ? "New" : "Old") + " regime saves you " + Ui.rupees(Math.abs(saving)) + " a year");
        }
        (saving >= 0 ? saveAsNew : saveAsOld).setSelected(true);
        saveButton.setEnabled(true);
        model.fireTableDataChanged(); // repaint the highlighted total
    }

    private void fillColumn(int column, TaxBreakdown b) {
        Object[] values = {
                Ui.rupees(b.grossIncome()), Ui.rupees(-b.standardDeduction()), Ui.rupees(b.taxableIncome()),
                Ui.rupees(b.slabTax()), Ui.rupees(-b.rebate()), Ui.rupees(b.surcharge()), Ui.rupees(b.cess()),
                Ui.rupees(b.totalTax()), String.format("%.2f%%", b.effectiveRatePercent()), Ui.rupees(b.monthlyTax())};
        for (int row = 0; row < values.length; row++) model.setValueAt(values[row], row, column);
    }

    private void clearResults() {
        newResult = null;
        oldResult = null;
        if (model.getRowCount() == 0) {
            for (String row : ROWS) model.addRow(new Object[]{row, EMPTY, EMPTY});
        } else {
            for (int row = 0; row < ROWS.length; row++) {
                model.setValueAt(EMPTY, row, 1);
                model.setValueAt(EMPTY, row, 2);
            }
        }
        verdict.setText(" ");
        saveButton.setEnabled(false);
    }

    /** Table column of the regime with the lower tax, or -1 when there is no result or they are equal. */
    private int cheaperColumn() {
        if (newResult == null || oldResult == null) return -1;
        double saving = oldResult.totalTax() - newResult.totalTax();
        if (Math.abs(saving) < 0.5) return -1;
        return saving > 0 ? 1 : 2;
    }

    private void save() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a name to save this calculation under.",
                    "Name needed", JOptionPane.WARNING_MESSAGE);
            nameField.requestFocusInWindow();
            return;
        }
        TaxBreakdown result = saveAsNew.isSelected() ? newResult : oldResult;
        try {
            new TaxRecordRepository(result.regime()).insert(name, result.grossIncome(), result.totalTax());
            JOptionPane.showMessageDialog(this, "Saved " + name + "'s calculation to the "
                    + result.regime().displayName() + " regime records.");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not save: " + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
