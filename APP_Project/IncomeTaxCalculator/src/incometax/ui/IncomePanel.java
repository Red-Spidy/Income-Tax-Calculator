package incometax.ui;

import incometax.db.IncomeProfileRepository;
import incometax.tax.IncomeField;
import incometax.tax.IncomeField.Section;
import incometax.tax.IncomeProfile;
import incometax.tax.IncomeProfile.AgeGroup;
import incometax.tax.IncomeProfile.BusinessType;
import incometax.tax.ItrAdvisor;
import incometax.tax.ItrSuggestion;
import incometax.tax.Regime;
import incometax.tax.TaxCalculator;
import incometax.tax.TotalTaxBreakdown;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * All of a person's incomes and deductions. Tax under both regimes and the ITR form update as the
 * user types; the chat assistant on the right sees the same values.
 */
final class IncomePanel extends JPanel {
    private static final Color INVALID = new Color(0xFDECEA);

    private final Map<IncomeField, JTextField> amountFields = new EnumMap<>(IncomeField.class);
    private final JTextField nameField = new JTextField(18);
    private final JComboBox<AgeGroup> ageBox = new JComboBox<>(AgeGroup.values());
    private final JCheckBox residentBox = new JCheckBox("Resident in India this year", true);
    private final JCheckBox directorBox = new JCheckBox("Director of a company during the year");
    private final JCheckBox unlistedBox = new JCheckBox("Held unlisted equity shares");
    private final JCheckBox foreignBox = new JCheckBox("Foreign assets or foreign income");
    private final JSpinner housesSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 20, 1));
    private final JComboBox<BusinessType> businessBox = new JComboBox<>(BusinessType.values());
    private final JEditorPane results = new JEditorPane("text/html", "");
    private final JLabel status = new JLabel(" ");
    private final Timer recalcTimer = new Timer(250, e -> recalculate());
    private final IncomeProfileRepository repository = new IncomeProfileRepository();

    /** Latest valid profile from the form; read by the chat assistant from a background thread. */
    private volatile IncomeProfile lastValid = IncomeProfile.empty();
    private Integer savedId;

    IncomePanel() {
        super(new BorderLayout());
        recalcTimer.setRepeats(false);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, formSide(), new ChatPanel(() -> lastValid));
        split.setResizeWeight(0.6);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
        recalculate();
    }

    // ---- layout ----

    private JComponent formSide() {
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.add(Ui.heading("Income & ITR", 20f), BorderLayout.NORTH);
        header.add(new JLabel("Yearly amounts in ₹; leave a field empty for 0. Hover over a field for help."),
                BorderLayout.CENTER);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        JPanel about = section("About you");
        addRow(about, "Name (only for saving)", nameField, "Used to name the saved profile. Never sent to the assistant.");
        addRow(about, "Age", ageBox, "Seniors get a higher tax-free limit in the old regime and larger 80D and 80TTB limits.");
        addWide(about, residentBox, "Untick if you were a non-resident this year; ITR-1 and ITR-4 are for residents only.");
        form.add(about);

        Map<Section, JPanel> sections = new EnumMap<>(Section.class);
        for (Section s : Section.values()) sections.put(s, section(s.title()));
        addRow(sections.get(Section.HOUSE_PROPERTY), "Number of house properties", housesSpinner,
                "Houses you own, including the one you live in. More than one rules out ITR-1 and ITR-4.");
        addRow(sections.get(Section.BUSINESS), "Type of business income", businessBox,
                "Presumptive (44AD / 44ADA) usually means ITR-4; regular business with books means ITR-3.");
        for (IncomeField field : IncomeField.values()) {
            JTextField box = new JTextField(12);
            box.setHorizontalAlignment(JTextField.RIGHT);
            box.getDocument().addDocumentListener(changeListener());
            amountFields.put(field, box);
            addRow(sections.get(field.section()), field.label(), box, field.help());
        }
        JPanel details = sections.get(Section.ITR_DETAILS);
        addWide(details, directorBox, "Directors must file ITR-2 or ITR-3.");
        addWide(details, unlistedBox, "Holding unlisted shares at any time in the year rules out ITR-1 and ITR-4.");
        addWide(details, foreignBox, "Foreign assets or income rule out ITR-1 and ITR-4.");
        for (Section s : Section.values()) form.add(sections.get(s));

        for (JComponent c : new JComponent[]{ageBox, businessBox}) {
            ((JComboBox<?>) c).addActionListener(e -> scheduleRecalculate());
        }
        for (JCheckBox box : new JCheckBox[]{residentBox, directorBox, unlistedBox, foreignBox}) {
            box.addActionListener(e -> scheduleRecalculate());
        }
        housesSpinner.addChangeListener(e -> scheduleRecalculate());

        JPanel formHolder = new JPanel(new BorderLayout()); // keeps sections at their natural height
        formHolder.add(form, BorderLayout.NORTH);
        JScrollPane formScroll = new JScrollPane(formHolder);
        formScroll.getVerticalScrollBar().setUnitIncrement(16);
        formScroll.setBorder(null);

        results.setEditable(false);
        results.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        JScrollPane resultScroll = new JScrollPane(results);
        resultScroll.setMinimumSize(new Dimension(100, 120));

        JButton save = new JButton("Save");
        JButton load = new JButton("Load…");
        JButton clear = new JButton("Clear");
        save.addActionListener(e -> save());
        load.addActionListener(e -> load());
        clear.addActionListener(e -> clear());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        for (JButton b : new JButton[]{save, load, clear}) buttons.add(b);
        JPanel actions = new JPanel(new BorderLayout());
        actions.add(status, BorderLayout.CENTER);
        actions.add(buttons, BorderLayout.EAST);

        // Form above, results below; the divider can be dragged.
        formScroll.setMinimumSize(new Dimension(100, 150));
        JSplitPane formAndResults = new JSplitPane(JSplitPane.VERTICAL_SPLIT, formScroll, resultScroll);
        formAndResults.setResizeWeight(0.55);
        formAndResults.setBorder(null);

        JPanel side = new JPanel(new BorderLayout(0, Ui.GAP));
        Ui.padded(side, 16);
        side.add(header, BorderLayout.NORTH);
        side.add(formAndResults, BorderLayout.CENTER);
        side.add(actions, BorderLayout.SOUTH);
        return side;
    }

    private static JPanel section(String title) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(title), BorderFactory.createEmptyBorder(2, 6, 6, 6)));
        panel.setAlignmentX(LEFT_ALIGNMENT);
        return panel;
    }

    /** The next free grid row in a section panel. */
    private static int nextRow(JPanel panel) {
        Object rows = panel.getClientProperty("rows");
        int row = rows == null ? 0 : (Integer) rows;
        panel.putClientProperty("rows", row + 1);
        return row;
    }

    private static void addRow(JPanel panel, String label, JComponent input, String help) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = nextRow(panel);
        c.insets = new Insets(3, 0, 3, 10);
        c.anchor = GridBagConstraints.WEST;
        JLabel text = new JLabel(label);
        text.setToolTipText(help);
        input.setToolTipText(help);
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(text, c);
        c.gridx = 1;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        c.anchor = GridBagConstraints.EAST;
        c.insets = new Insets(3, 0, 3, 0);
        panel.add(input, c);
    }

    private static void addWide(JPanel panel, JComponent input, String help) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = nextRow(panel);
        c.gridx = 0;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(2, 0, 2, 0);
        input.setToolTipText(help);
        panel.add(input, c);
    }

    private DocumentListener changeListener() {
        return new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { scheduleRecalculate(); }
            public void removeUpdate(DocumentEvent e) { scheduleRecalculate(); }
            public void changedUpdate(DocumentEvent e) { scheduleRecalculate(); }
        };
    }

    // ---- reading and showing the profile ----

    private void scheduleRecalculate() {
        recalcTimer.restart();
    }

    /** Reads the form; returns null and marks the bad boxes when an amount is not a valid number. */
    private IncomeProfile readProfile(List<String> invalidLabels) {
        Map<IncomeField, Double> amounts = new EnumMap<>(IncomeField.class);
        for (Map.Entry<IncomeField, JTextField> entry : amountFields.entrySet()) {
            JTextField box = entry.getValue();
            String text = box.getText().trim();
            try {
                amounts.put(entry.getKey(), text.isEmpty() ? 0 : Ui.parseAmount(text));
                box.setBackground(UIManager.getColor("TextField.background"));
            } catch (NumberFormatException e) {
                invalidLabels.add(entry.getKey().label());
                box.setBackground(INVALID);
            }
        }
        if (!invalidLabels.isEmpty()) return null;
        return new IncomeProfile(amounts, (AgeGroup) ageBox.getSelectedItem(), residentBox.isSelected(),
                directorBox.isSelected(), unlistedBox.isSelected(), foreignBox.isSelected(),
                (Integer) housesSpinner.getValue(), (BusinessType) businessBox.getSelectedItem());
    }

    private void recalculate() {
        List<String> invalid = new ArrayList<>();
        IncomeProfile profile = readProfile(invalid);
        if (profile == null) {
            results.setText("<html><body style='font-family:sans-serif; padding:6px'><span style='color:#B3261E'>"
                    + "Please fix: " + String.join(", ", invalid) + " (numbers only, e.g. 150000).</span></body></html>");
            return;
        }
        lastValid = profile;
        results.setText(resultsHtml(profile));
        results.setCaretPosition(0);
    }

    private static String resultsHtml(IncomeProfile p) {
        TotalTaxBreakdown n = TaxCalculator.breakdown(Regime.NEW, p);
        TotalTaxBreakdown o = TaxCalculator.breakdown(Regime.OLD, p);
        ItrSuggestion itr = ItrAdvisor.suggest(p);
        double saving = o.totalTax() - n.totalTax();
        String verdict = Math.abs(saving) < 0.5 ? "Both regimes cost the same."
                : (saving > 0 ? "New" : "Old") + " regime saves you " + Ui.rupees(Math.abs(saving)) + " a year.";

        // Headline first: the regime to pick and the ITR form; details below.
        StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif; padding:4px 6px'>");
        html.append("<p style='margin-top:0'><span style='color:#1E7B34'><b>").append(verdict).append("</b></span>")
                .append("<br><b>ITR form to file: ").append(itr.form()).append("</b></p>");
        html.append("<table width='100%' cellspacing='0' cellpadding='3'>")
                .append("<tr><td></td><td align='right'><b>New regime</b></td><td align='right'><b>Old regime</b></td></tr>");
        row(html, "Total income", n.totalIncome(), o.totalIncome(), false);
        row(html, "Deductions allowed", n.deductions(), o.deductions(), false);
        row(html, "Tax at slab rates", n.slabTax(), o.slabTax(), false);
        row(html, "Tax on capital gains", n.specialRateTax(), o.specialRateTax(), false);
        row(html, "87A rebate", -n.rebate(), -o.rebate(), false);
        row(html, "Surcharge + cess", n.surcharge() + n.cess(), o.surcharge() + o.cess(), false);
        row(html, "Total tax", n.totalTax(), o.totalTax(), true);
        html.append("</table>");

        html.append("<p><b>Why ").append(itr.form()).append(":</b></p><ul>");
        for (String reason : itr.reasons()) html.append("<li>").append(escape(reason)).append("</li>");
        html.append("</ul><p style='color:#666666; font-size:smaller'>").append(escape(ItrSuggestion.PROVISIONAL_NOTE))
                .append("</p></body></html>");
        return html.toString();
    }

    private static void row(StringBuilder html, String label, double newValue, double oldValue, boolean bold) {
        String open = bold ? "<b>" : "";
        String close = bold ? "</b>" : "";
        html.append("<tr><td>").append(open).append(label).append(close).append("</td><td align='right'>")
                .append(open).append(Ui.rupees(newValue)).append(close).append("</td><td align='right'>")
                .append(open).append(Ui.rupees(oldValue)).append(close).append("</td></tr>");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void fill(String name, IncomeProfile p) {
        nameField.setText(name);
        for (Map.Entry<IncomeField, JTextField> entry : amountFields.entrySet()) {
            double amount = p.amount(entry.getKey());
            entry.getValue().setText(amount == 0 ? "" : Ui.plain(amount));
        }
        ageBox.setSelectedItem(p.ageGroup());
        residentBox.setSelected(p.resident());
        directorBox.setSelected(p.director());
        unlistedBox.setSelected(p.unlistedShares());
        foreignBox.setSelected(p.foreignAssetsOrIncome());
        housesSpinner.setValue(p.houseProperties());
        businessBox.setSelectedItem(p.businessType());
        recalculate();
    }

    // ---- save, load, clear ----

    private void save() {
        String name = nameField.getText().trim();
        List<String> invalid = new ArrayList<>();
        IncomeProfile profile = readProfile(invalid);
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a name to save this profile under.", "Name needed",
                    JOptionPane.WARNING_MESSAGE);
            nameField.requestFocusInWindow();
            return;
        }
        if (profile == null) {
            JOptionPane.showMessageDialog(this, "Please fix: " + String.join(", ", invalid), "Not saved",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            savedId = repository.save(savedId, name, profile);
            status.setText("Saved " + name + "'s profile.");
        } catch (SQLException e) {
            showError("Could not save the profile", e);
        }
    }

    private void load() {
        List<IncomeProfileRepository.Summary> saved;
        try {
            saved = repository.list();
        } catch (SQLException e) {
            showError("Could not list saved profiles", e);
            return;
        }
        if (saved.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No saved profiles yet. Fill in the form and press Save.");
            return;
        }
        JList<IncomeProfileRepository.Summary> list = new JList<>(saved.toArray(new IncomeProfileRepository.Summary[0]));
        list.setSelectedIndex(0);
        list.setVisibleRowCount(Math.min(saved.size(), 8));
        String[] options = {"Load", "Delete", "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, new JScrollPane(list), "Saved profiles",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        IncomeProfileRepository.Summary picked = list.getSelectedValue();
        if (picked == null || choice < 0 || choice == 2) return;
        try {
            if (choice == 0) {
                IncomeProfile profile = repository.load(picked.id());
                if (profile == null) return;
                fill(picked.name(), profile);
                savedId = picked.id();
                status.setText("Loaded " + picked.name() + "'s profile.");
            } else if (JOptionPane.showConfirmDialog(this, "Delete " + picked.name() + "'s saved profile?",
                    "Delete profile", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                repository.delete(picked.id());
                if (Integer.valueOf(picked.id()).equals(savedId)) savedId = null;
                status.setText("Deleted " + picked.name() + "'s profile.");
            }
        } catch (SQLException e) {
            showError("Could not open the profile", e);
        }
    }

    private void clear() {
        savedId = null;
        fill("", IncomeProfile.empty());
        status.setText(" ");
    }

    private void showError(String what, SQLException e) {
        JOptionPane.showMessageDialog(this, what + ": " + e.getMessage(), "Database error", JOptionPane.ERROR_MESSAGE);
    }
}
