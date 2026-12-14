package incometax.ui;

import incometax.db.TaxRecord;
import incometax.db.TaxRecordRepository;
import incometax.tax.Regime;
import incometax.tax.TaxCalculator;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/** Saved calculations for one regime, with search, edit and delete. */
final class RecordsPanel extends JPanel {
    private static final Color ERROR_COLOR = new Color(0xB3261E);
    private final JComboBox<Regime> regimeBox = new JComboBox<>(new Regime[]{Regime.NEW, Regime.OLD});
    private final JTextField searchField = new JTextField(16);
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"Name", "Gross salary", "Tax"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? String.class : Double.class; // numeric sorting for money columns
        }
    };
    private final JTable table = new JTable(model);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
    private final JLabel status = new JLabel(" ");
    private List<TaxRecord> records = List.of();

    RecordsPanel() {
        super(new BorderLayout(0, Ui.GAP));
        Ui.padded(this, 16);
        add(header(), BorderLayout.NORTH);
        add(recordsTable(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
    }

    private JComponent header() {
        regimeBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText(((Regime) value).displayName() + " regime");
                return this;
            }
        });
        regimeBox.addActionListener(e -> reload());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applySearch(); }
            public void removeUpdate(DocumentEvent e) { applySearch(); }
            public void changedUpdate(DocumentEvent e) { applySearch(); }
        });

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filters.add(new JLabel("Regime"));
        filters.add(regimeBox);
        filters.add(Box.createHorizontalStrut(8));
        filters.add(new JLabel("Search name"));
        filters.add(searchField);

        JPanel header = new JPanel(new BorderLayout());
        header.add(Ui.heading("Saved records", 20f), BorderLayout.WEST);
        header.add(filters, BorderLayout.EAST);
        return header;
    }

    private JComponent recordsTable() {
        table.setRowSorter(sorter);
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer money = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value == null ? "" : Ui.rupees((Double) value));
            }
        };
        money.setHorizontalAlignment(SwingConstants.RIGHT);
        table.setDefaultRenderer(Double.class, money);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() != -1) edit();
            }
        });
        return new JScrollPane(table);
    }

    private JComponent footer() {
        JButton edit = new JButton("Edit");
        JButton delete = new JButton("Delete");
        JButton deleteAll = new JButton("Delete all");
        JButton refresh = new JButton("Refresh");
        edit.addActionListener(e -> edit());
        delete.addActionListener(e -> delete());
        deleteAll.addActionListener(e -> deleteAll());
        refresh.addActionListener(e -> reload());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        for (JButton b : new JButton[]{refresh, edit, delete, deleteAll}) buttons.add(b);
        JPanel footer = new JPanel(new BorderLayout());
        footer.add(status, BorderLayout.CENTER); // takes the space left of the buttons; long text ends in "..."
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private Regime regime() {
        return (Regime) regimeBox.getSelectedItem();
    }

    /** Loads the selected regime's records from the database. */
    void reload() {
        String error = null;
        try {
            records = new TaxRecordRepository(regime()).findAll();
        } catch (SQLException e) {
            records = List.of();
            error = "Could not load records: " + e.getMessage();
        }
        model.setRowCount(0);
        for (TaxRecord r : records) model.addRow(new Object[]{r.name(), r.income(), r.tax()});

        status.setForeground(error != null ? ERROR_COLOR : UIManager.getColor("Label.foreground"));
        status.setToolTipText(error);
        if (error != null) status.setText(error);
        else if (records.isEmpty()) status.setText("No records yet. Calculate your tax and press Save.");
        else status.setText(records.size() + (records.size() == 1 ? " record" : " records"));
    }

    private void applySearch() {
        String text = searchField.getText().trim();
        sorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text), 0));
    }

    /** The record in the selected row, or null (after telling the user) when nothing is selected. */
    private TaxRecord selectedRecord() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Select a record first.");
            return null;
        }
        return records.get(table.convertRowIndexToModel(viewRow));
    }

    private void edit() {
        TaxRecord record = selectedRecord();
        if (record == null) return;
        JTextField name = new JTextField(record.name(), 18);
        JTextField income = new JTextField(BigDecimal.valueOf(record.income()).stripTrailingZeros().toPlainString(), 18);
        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.add(new JLabel("Name"));
        form.add(name);
        form.add(new JLabel("Gross annual salary (₹)"));
        form.add(income);
        if (JOptionPane.showConfirmDialog(this, form, "Edit record", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        String newName = name.getText().trim();
        double newIncome;
        try {
            newIncome = Ui.parseAmount(income.getText());
        } catch (NumberFormatException e) {
            newIncome = -1;
        }
        if (newName.isEmpty() || newIncome < 0) {
            JOptionPane.showMessageDialog(this, "Enter a name and a valid salary.", "Not saved",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            new TaxRecordRepository(regime()).update(record.id(), newName, newIncome,
                    TaxCalculator.calculateTax(regime(), newIncome));
            reload();
        } catch (SQLException e) {
            showError("Could not update the record", e);
        }
    }

    private void delete() {
        TaxRecord record = selectedRecord();
        if (record == null) return;
        if (JOptionPane.showConfirmDialog(this, "Delete " + record.name() + "'s record?", "Delete record",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            new TaxRecordRepository(regime()).delete(record.id());
            reload();
        } catch (SQLException e) {
            showError("Could not delete the record", e);
        }
    }

    private void deleteAll() {
        if (records.isEmpty()) return;
        String message = "Delete all " + records.size() + " " + regime().displayName()
                + " regime records? This cannot be undone.";
        if (JOptionPane.showConfirmDialog(this, message, "Delete all records", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        try {
            new TaxRecordRepository(regime()).deleteAll();
            reload();
        } catch (SQLException e) {
            showError("Could not delete the records", e);
        }
    }

    private void showError(String what, SQLException e) {
        JOptionPane.showMessageDialog(this, what + ": " + e.getMessage(), "Database error",
                JOptionPane.ERROR_MESSAGE);
    }
}
