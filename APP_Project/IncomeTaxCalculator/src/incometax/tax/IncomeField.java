package incometax.tax;

/**
 * Every amount a person can enter on the Income & ITR page. This one list drives the form,
 * the saved JSON, what the AI assistant sees, and the field help the chatbot gives.
 * Section numbers are the familiar Income-tax Act 1961 ones; the 2025 Act renumbers them.
 */
public enum IncomeField {
    GROSS_SALARY(Section.SALARY, "Gross annual salary",
            "Total salary or pension for the year before any deductions (Form 16, gross salary)."),
    HRA_EXEMPTION(Section.SALARY, "HRA exemption",
            "Exempt part of house rent allowance, as shown in Form 16. Old regime only."),

    RENT_RECEIVED(Section.HOUSE_PROPERTY, "Annual rent received",
            "Rent received for the year from a let-out house. Leave 0 if you live in it yourself."),
    MUNICIPAL_TAX(Section.HOUSE_PROPERTY, "Municipal tax paid",
            "Property tax you paid to the local body for the let-out house."),
    HOME_LOAN_INTEREST(Section.HOUSE_PROPERTY, "Home-loan interest",
            "Interest (not principal) paid on a housing loan this year. Principal goes in 80C. "
                    + "For a self-occupied house it is allowed only in the old regime, up to ₹2 lakh."),

    SAVINGS_INTEREST(Section.OTHER_SOURCES, "Savings account interest",
            "Interest credited to savings bank accounts (see bank statements or Form 26AS / AIS)."),
    FD_INTEREST(Section.OTHER_SOURCES, "FD / RD interest",
            "Interest earned on fixed and recurring deposits, even if it was reinvested."),
    DIVIDENDS(Section.OTHER_SOURCES, "Dividends",
            "Dividends from shares and mutual funds; taxed at slab rates."),
    OTHER_INCOME(Section.OTHER_SOURCES, "Other income",
            "Any other taxable income, e.g. family pension or gifts above ₹50,000 from non-relatives."),

    STCG_EQUITY(Section.CAPITAL_GAINS, "Short-term gains on shares / equity funds",
            "Listed shares or equity mutual funds held 12 months or less (section 111A). Taxed at 20%."),
    LTCG_EQUITY(Section.CAPITAL_GAINS, "Long-term gains on shares / equity funds",
            "Listed shares or equity mutual funds held over 12 months (section 112A). "
                    + "The first ₹1.25 lakh a year is tax-free; the rest is taxed at 12.5%."),
    OTHER_STCG(Section.CAPITAL_GAINS, "Other short-term gains",
            "Short-term gains on other assets, e.g. debt funds or gold; taxed at slab rates."),
    OTHER_LTCG(Section.CAPITAL_GAINS, "Other long-term gains",
            "Long-term gains on other assets, e.g. property or gold; taxed at 12.5%."),

    BUSINESS_INCOME(Section.BUSINESS, "Business / professional income",
            "Net profit. Presumptive: 6% (digital receipts) or 8% of turnover under 44AD, "
                    + "or 50% of professional receipts under 44ADA."),

    DEDUCTION_80C(Section.DEDUCTIONS, "80C investments",
            "PPF, EPF, ELSS, life insurance premium, home-loan principal, children's tuition fees. "
                    + "Up to ₹1.5 lakh. Old regime only."),
    DEDUCTION_80D(Section.DEDUCTIONS, "80D health insurance",
            "Health insurance premium for yourself and family: up to ₹25,000 (₹50,000 if 60 or above). "
                    + "Old regime only."),
    DEDUCTION_80CCD_1B(Section.DEDUCTIONS, "80CCD(1B) extra NPS",
            "Your own additional NPS contribution, up to ₹50,000 on top of 80C. Old regime only."),
    DEDUCTION_80E(Section.DEDUCTIONS, "80E education-loan interest",
            "Interest on a loan for higher education, no upper limit. Old regime only."),

    AGRICULTURAL_INCOME(Section.ITR_DETAILS, "Agricultural income",
            "Agricultural income is exempt, but more than ₹5,000 rules out ITR-1 and ITR-4.");

    /** Groups of fields, shown as sections on the form. */
    public enum Section {
        SALARY("Salary"),
        HOUSE_PROPERTY("House property"),
        OTHER_SOURCES("Other sources"),
        CAPITAL_GAINS("Capital gains"),
        BUSINESS("Business or profession"),
        DEDUCTIONS("Deductions (old regime only)"),
        ITR_DETAILS("Other details");

        private final String title;

        Section(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    private final Section section;
    private final String label;
    private final String help;

    IncomeField(Section section, String label, String help) {
        this.section = section;
        this.label = label;
        this.help = help;
    }

    public Section section() {
        return section;
    }

    public String label() {
        return label;
    }

    public String help() {
        return help;
    }

    /** Stable lower-case key used in saved JSON and in the AI tools, e.g. "gross_salary". */
    public String key() {
        return name().toLowerCase();
    }

    /** The field with this key, or null when there is none. */
    public static IncomeField fromKey(String key) {
        for (IncomeField field : values()) {
            if (field.key().equals(key)) return field;
        }
        return null;
    }
}
