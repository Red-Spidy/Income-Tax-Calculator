package incometax.tax;

import java.util.List;

/** The ITR form a person should file, and the plain-English reasons for it. */
public record ItrSuggestion(String form, List<String> reasons) {
    /** ITR forms for FY 2026-27 under the Income-tax Act 2025 are not notified yet. */
    public static final String PROVISIONAL_NOTE = "Based on the current ITR-1 to ITR-4 rules. The forms for "
            + TaxCalculator.FINANCIAL_YEAR + " under the Income-tax Act 2025 are not notified yet, so check "
            + "the final forms before filing.";

    public ItrSuggestion {
        reasons = List.copyOf(reasons);
    }
}
