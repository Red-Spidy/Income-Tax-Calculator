package incometax.tax;

/**
 * Income tax for a resident individual below 60 earning a salary, under the rules for
 * FY 2026-27 (AY 2027-28). Budget 2026 kept the Budget 2025 slabs, deductions and rebates.
 *
 * <p>Steps: gross salary minus standard deduction = taxable income, then slab tax,
 * then Section 87A rebate (with marginal relief in the new regime), then surcharge
 * (with marginal relief), then 4% health and education cess.
 *
 * <p>Not modelled: other deductions (80C etc.), age-based exemptions, special-rate income
 * such as capital gains, and the Section 288A/288B rounding to the nearest ₹10.
 */
public final class TaxCalculator {
    public static final String FINANCIAL_YEAR = "FY 2026-27";
    static final double CESS_RATE = 0.04;

    private record Rules(
            double standardDeduction,
            double[] slabUpperLimits,   // last slab is open-ended
            double[] slabRates,
            double rebateIncomeLimit,   // Section 87A: taxable income up to this...
            double maxRebate,           // ...gets up to this much tax rebated
            boolean rebateMarginalRelief,
            double[] surchargeThresholds,
            double[] surchargeRates) {
    }

    private static final double OPEN = Double.POSITIVE_INFINITY;

    private static final Rules NEW_REGIME = new Rules(
            75_000,
            new double[]{4_00_000, 8_00_000, 12_00_000, 16_00_000, 20_00_000, 24_00_000, OPEN},
            new double[]{0.00, 0.05, 0.10, 0.15, 0.20, 0.25, 0.30},
            12_00_000, 60_000, true,
            new double[]{50_00_000, 1_00_00_000, 2_00_00_000},       // capped at 25% in the new regime
            new double[]{0.10, 0.15, 0.25});

    private static final Rules OLD_REGIME = new Rules(
            50_000,
            new double[]{2_50_000, 5_00_000, 10_00_000, OPEN},
            new double[]{0.00, 0.05, 0.20, 0.30},
            5_00_000, 12_500, false,
            new double[]{50_00_000, 1_00_00_000, 2_00_00_000, 5_00_00_000},
            new double[]{0.10, 0.15, 0.25, 0.37});

    private TaxCalculator() {
    }

    /** Total tax payable (including surcharge and cess) on a gross annual salary, rounded to paise. */
    public static double calculateTax(Regime regime, double grossIncome) {
        return breakdown(regime, grossIncome).totalTax();
    }

    /** Every step of the calculation for a gross annual salary; the total is rounded to paise. */
    public static TaxBreakdown breakdown(Regime regime, double grossIncome) {
        if (Double.isNaN(grossIncome) || Double.isInfinite(grossIncome) || grossIncome < 0) {
            throw new IllegalArgumentException("Income must be a non-negative number: " + grossIncome);
        }
        Rules rules = rulesFor(regime);
        double deduction = Math.min(grossIncome, rules.standardDeduction());
        double taxable = grossIncome - deduction;
        double slabTax = slabTax(rules, taxable);
        double taxAfterRebate = taxAfterRebate(rules, taxable);
        double taxWithSurcharge = applySurcharge(rules, taxable);
        double total = Math.round(taxWithSurcharge * (1 + CESS_RATE) * 100) / 100.0;
        return new TaxBreakdown(regime, grossIncome, deduction, taxable, slabTax,
                slabTax - taxAfterRebate,
                taxWithSurcharge - taxAfterRebate,
                total - taxWithSurcharge,
                total);
    }

    private static Rules rulesFor(Regime regime) {
        return switch (regime) {
            case NEW -> NEW_REGIME;
            case OLD -> OLD_REGIME;
        };
    }

    private static double slabTax(Rules rules, double taxable) {
        double tax = 0;
        double lowerLimit = 0;
        for (int i = 0; i < rules.slabUpperLimits().length && taxable > lowerLimit; i++) {
            double upperLimit = rules.slabUpperLimits()[i];
            tax += (Math.min(taxable, upperLimit) - lowerLimit) * rules.slabRates()[i];
            lowerLimit = upperLimit;
        }
        return tax;
    }

    private static double taxAfterRebate(Rules rules, double taxable) {
        double tax = slabTax(rules, taxable);
        if (taxable <= rules.rebateIncomeLimit()) {
            return tax - Math.min(tax, rules.maxRebate());
        }
        if (rules.rebateMarginalRelief()) {
            // Tax may not exceed the income earned above the rebate limit.
            return Math.min(tax, taxable - rules.rebateIncomeLimit());
        }
        return tax;
    }

    private static double surchargeRate(Rules rules, double taxable) {
        double rate = 0;
        for (int i = 0; i < rules.surchargeThresholds().length; i++) {
            if (taxable > rules.surchargeThresholds()[i]) rate = rules.surchargeRates()[i];
        }
        return rate;
    }

    private static double applySurcharge(Rules rules, double taxable) {
        double tax = taxAfterRebate(rules, taxable);
        double rate = surchargeRate(rules, taxable);
        if (rate == 0) return tax;

        // Marginal relief: crossing a surcharge threshold may not cost more than
        // the income earned above that threshold.
        double threshold = 0;
        for (double t : rules.surchargeThresholds()) {
            if (taxable > t) threshold = t;
        }
        double totalAtThreshold = taxAfterRebate(rules, threshold) * (1 + surchargeRate(rules, threshold));
        return Math.min(tax * (1 + rate), totalAtThreshold + (taxable - threshold));
    }
}
