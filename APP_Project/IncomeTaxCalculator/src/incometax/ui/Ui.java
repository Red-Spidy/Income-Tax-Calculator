package incometax.ui;

import javax.swing.*;
import java.awt.*;

/** Small shared helpers for formatting and styling the screens. */
final class Ui {
    static final Color ACCENT = new Color(0x2E6DA4);
    static final Color GOOD = new Color(0x1E7B34);
    static final int GAP = 12;

    private Ui() {
    }

    /** Whole rupees with Indian digit grouping, e.g. 1275000 -> "₹12,75,000". */
    static String rupees(double amount) {
        long rounded = Math.round(Math.abs(amount));
        String digits = Long.toString(rounded);
        // Last three digits form one group, everything before it is grouped in pairs: 12,34,567
        int split = Math.max(0, digits.length() - 3);
        StringBuilder out = new StringBuilder(digits.substring(split));
        String head = digits.substring(0, split);
        while (!head.isEmpty()) {
            int pairStart = Math.max(0, head.length() - 2);
            out.insert(0, head.substring(pairStart) + ",");
            head = head.substring(0, pairStart);
        }
        return (amount < 0 && rounded != 0 ? "-₹" : "₹") + out;
    }

    /** A label in a larger, bold version of the current font. */
    static JLabel heading(String text, float size) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, size));
        return label;
    }

    /** Wraps a component with even padding on all sides. */
    static <T extends JComponent> T padded(T component, int padding) {
        component.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        return component;
    }

    /** An amount as plain digits for an edit box: 1275000.0 -> "1275000", 12.5 -> "12.5". */
    static String plain(double amount) {
        return java.math.BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString();
    }

    /** Parses a rupee amount typed by the user, allowing commas, spaces and a leading ₹. */
    static double parseAmount(String text) {
        double value = Double.parseDouble(text.replaceAll("[₹,\\s]", ""));
        if (value < 0 || Double.isInfinite(value) || Double.isNaN(value)) {
            throw new NumberFormatException("not a valid amount: " + text);
        }
        return value;
    }
}
