package incometax.tax;

/**
 * Tax on all of a person's income under one regime, step by step.
 * totalIncome = slabIncome + equityShortTermGains + equityLongTermGains + otherLongTermGains;
 * totalTax = slabTax + specialRateTax - rebate + surcharge + cess.
 */
public record TotalTaxBreakdown(
        Regime regime,
        double grossSalary,
        double standardDeduction,
        double hraExemption,
        double salaryIncome,          // after standard deduction and HRA exemption
        double housePropertyIncome,   // negative for an allowed loss
        double otherSourcesIncome,
        double businessIncome,
        double otherShortTermGains,   // taxed at slab rates
        double deductions,            // Chapter VI-A (80C, 80D, ...) actually allowed
        double slabIncome,            // income taxed at slab rates, after deductions
        double equityShortTermGains,  // 111A, 20%
        double equityLongTermGains,   // 112A, 12.5% above the exemption
        double otherLongTermGains,    // 12.5%
        double totalIncome,
        double slabTax,
        double specialRateTax,
        double rebate,
        double surcharge,
        double cess,
        double totalTax) {

    /** Total tax as a percentage of total income (0 when there is no income). */
    public double effectiveRatePercent() {
        return totalIncome == 0 ? 0 : totalTax / totalIncome * 100;
    }
}
