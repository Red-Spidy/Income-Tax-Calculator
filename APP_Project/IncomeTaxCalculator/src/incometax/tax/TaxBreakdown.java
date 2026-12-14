package incometax.tax;

/**
 * How the tax on one gross salary was worked out, step by step.
 * totalTax = slabTax - rebate + surcharge + cess.
 */
public record TaxBreakdown(
        Regime regime,
        double grossIncome,
        double standardDeduction,
        double taxableIncome,
        double slabTax,
        double rebate,
        double surcharge,
        double cess,
        double totalTax) {

    public double monthlyTax() {
        return totalTax / 12;
    }

    /** Total tax as a percentage of gross income (0 when there is no income). */
    public double effectiveRatePercent() {
        return grossIncome == 0 ? 0 : totalTax / grossIncome * 100;
    }
}
