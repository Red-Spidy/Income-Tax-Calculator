package incometax.tax;

import incometax.tax.IncomeProfile.AgeGroup;

import static incometax.tax.IncomeField.*;

/**
 * Income tax for an individual under the rules for FY 2026-27 (AY 2027-28). Budget 2026 kept the
 * Budget 2025 slabs, deductions and rebates.
 *
 * <p>Steps: income under each head (salary after standard deduction, house property, other sources,
 * business, slab-rate gains), minus old-regime deductions = slab income; plus equity and long-term
 * gains taxed at special rates = total income. Then slab tax and special-rate tax, Section 87A
 * rebate, surcharge (with marginal relief) and 4% health and education cess.
 *
 * <p>Not modelled: carried-forward losses, 80G, 80D for parents, partial integration of
 * agricultural income, the 15% surcharge cap on dividends, AMT, and the Section 288A/288B
 * rounding to the nearest ₹10.
 */
public final class TaxCalculator {
    public static final String FINANCIAL_YEAR = "FY 2026-27";
    static final double CESS_RATE = 0.04;

    static final double SELF_OCCUPIED_INTEREST_CAP = 2_00_000;
    static final double HOUSE_PROPERTY_LOSS_SET_OFF_CAP = 2_00_000;
    static final double LTCG_EQUITY_EXEMPTION = 1_25_000;
    static final double STCG_EQUITY_RATE = 0.20;
    static final double LTCG_RATE = 0.125;
    static final double CAPITAL_GAINS_SURCHARGE_CAP = 0.15;

    private record Rules(
            double standardDeduction,
            double[] slabUpperLimits,   // last slab is open-ended; the first is the nil-rate slab
            double[] slabRates,
            double rebateIncomeLimit,   // Section 87A: total income up to this...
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

    private static final double[] OLD_SURCHARGE_THRESHOLDS = {50_00_000, 1_00_00_000, 2_00_00_000, 5_00_00_000};
    private static final double[] OLD_SURCHARGE_RATES = {0.10, 0.15, 0.25, 0.37};

    private static final Rules OLD_REGIME = new Rules(
            50_000,
            new double[]{2_50_000, 5_00_000, 10_00_000, OPEN},
            new double[]{0.00, 0.05, 0.20, 0.30},
            5_00_000, 12_500, false, OLD_SURCHARGE_THRESHOLDS, OLD_SURCHARGE_RATES);

    private static final Rules OLD_REGIME_SENIOR = new Rules(
            50_000,
            new double[]{3_00_000, 5_00_000, 10_00_000, OPEN},
            new double[]{0.00, 0.05, 0.20, 0.30},
            5_00_000, 12_500, false, OLD_SURCHARGE_THRESHOLDS, OLD_SURCHARGE_RATES);

    private static final Rules OLD_REGIME_SUPER_SENIOR = new Rules(
            50_000,
            new double[]{5_00_000, 10_00_000, OPEN},
            new double[]{0.00, 0.20, 0.30},
            5_00_000, 12_500, false, OLD_SURCHARGE_THRESHOLDS, OLD_SURCHARGE_RATES);

    private TaxCalculator() {
    }

    /** Total tax payable (including surcharge and cess) on a gross annual salary, rounded to paise. */
    public static double calculateTax(Regime regime, double grossIncome) {
        return breakdown(regime, grossIncome).totalTax();
    }

    /** Every step of the calculation for a resident below 60 whose only income is a salary. */
    public static TaxBreakdown breakdown(Regime regime, double grossIncome) {
        if (Double.isNaN(grossIncome) || Double.isInfinite(grossIncome) || grossIncome < 0) {
            throw new IllegalArgumentException("Income must be a non-negative number: " + grossIncome);
        }
        TotalTaxBreakdown b = breakdown(regime, IncomeProfile.salaryOnly(grossIncome));
        return new TaxBreakdown(regime, grossIncome, b.standardDeduction(), b.totalIncome(),
                b.slabTax() + b.specialRateTax(), b.rebate(), b.surcharge(), b.cess(), b.totalTax());
    }

    /** Every step of the calculation for all of a person's income under one regime. */
    public static TotalTaxBreakdown breakdown(Regime regime, IncomeProfile p) {
        boolean oldRegime = regime == Regime.OLD;
        Rules rules = rulesFor(regime, p.ageGroup());

        // Salary
        double grossSalary = p.amount(GROSS_SALARY);
        double standardDeduction = Math.min(grossSalary, rules.standardDeduction());
        double hraExemption = oldRegime ? Math.min(p.amount(HRA_EXEMPTION), grossSalary - standardDeduction) : 0;
        double salary = grossSalary - standardDeduction - hraExemption;

        // House property, other sources, business, slab-rate gains
        double houseProperty = housePropertyIncome(p, oldRegime);
        double otherSources = p.amount(SAVINGS_INTEREST) + p.amount(FD_INTEREST) + p.amount(DIVIDENDS)
                + p.amount(OTHER_INCOME);
        double business = p.amount(BUSINESS_INCOME);
        double otherShortTermGains = p.amount(OTHER_STCG);
        double grossSlabIncome = Math.max(0, salary + houseProperty + otherSources + business + otherShortTermGains);

        // Deductions never reduce income taxed at special rates.
        double deductions = oldRegime ? Math.min(oldRegimeDeductions(p), grossSlabIncome) : 0;
        double slabIncome = grossSlabIncome - deductions;

        // Gains at special rates; residents can use any unused nil-rate slab against them.
        double stcg = p.amount(STCG_EQUITY);
        double ltcg = p.amount(LTCG_EQUITY);
        double otherLtcg = p.amount(OTHER_LTCG);
        double totalIncome = slabIncome + stcg + ltcg + otherLtcg;

        double unusedExemption = p.resident() ? Math.max(0, rules.slabUpperLimits()[0] - slabIncome) : 0;
        double taxableStcg = stcg - Math.min(stcg, unusedExemption);
        unusedExemption -= stcg - taxableStcg;
        double ltcgAboveExemption = Math.max(0, ltcg - LTCG_EQUITY_EXEMPTION);
        double taxableLtcg = ltcgAboveExemption - Math.min(ltcgAboveExemption, unusedExemption);
        unusedExemption -= ltcgAboveExemption - taxableLtcg;
        double taxableOtherLtcg = otherLtcg - Math.min(otherLtcg, unusedExemption);

        double slabTax = slabTax(rules, slabIncome);
        double stcgTax = taxableStcg * STCG_EQUITY_RATE;
        double specialRateTax = stcgTax + (taxableLtcg + taxableOtherLtcg) * LTCG_RATE;

        double rebate = rebate(rules, p.resident(), totalIncome, slabTax, stcgTax, specialRateTax);
        double slabTaxAfterRebate = slabTax - Math.min(slabTax, rebate);
        double specialTaxAfterRebate = specialRateTax - (rebate - Math.min(slabTax, rebate));

        double surcharge = surcharge(rules, totalIncome, slabIncome, slabTaxAfterRebate, specialTaxAfterRebate);
        double taxWithSurcharge = slabTaxAfterRebate + specialTaxAfterRebate + surcharge;
        double total = Math.round(taxWithSurcharge * (1 + CESS_RATE) * 100) / 100.0;

        return new TotalTaxBreakdown(regime, grossSalary, standardDeduction, hraExemption, salary, houseProperty,
                otherSources, business, otherShortTermGains, deductions, slabIncome, stcg, ltcg, otherLtcg,
                totalIncome, slabTax, specialRateTax, rebate, surcharge, total - taxWithSurcharge, total);
    }

    private static Rules rulesFor(Regime regime, AgeGroup age) {
        return switch (regime) {
            case NEW -> NEW_REGIME;
            case OLD -> switch (age) {
                case BELOW_60 -> OLD_REGIME;
                case SENIOR -> OLD_REGIME_SENIOR;
                case SUPER_SENIOR -> OLD_REGIME_SUPER_SENIOR;
            };
        };
    }

    /**
     * Let-out: 70% of (rent - municipal tax) minus loan interest. Self-occupied: minus interest up to
     * ₹2 lakh, old regime only. A loss reduces other income by up to ₹2 lakh in the old regime only.
     */
    private static double housePropertyIncome(IncomeProfile p, boolean oldRegime) {
        double rent = p.amount(RENT_RECEIVED);
        double interest = p.amount(HOME_LOAN_INTEREST);
        double income;
        if (rent > 0) {
            double netAnnualValue = rent - Math.min(p.amount(MUNICIPAL_TAX), rent);
            income = netAnnualValue * 0.7 - interest;
        } else {
            income = oldRegime ? -Math.min(interest, SELF_OCCUPIED_INTEREST_CAP) : 0;
        }
        if (income < 0) income = oldRegime ? Math.max(income, -HOUSE_PROPERTY_LOSS_SET_OFF_CAP) : 0;
        return income;
    }

    private static double oldRegimeDeductions(IncomeProfile p) {
        boolean senior = p.ageGroup() != AgeGroup.BELOW_60;
        double interestDeduction = senior
                ? Math.min(p.amount(SAVINGS_INTEREST) + p.amount(FD_INTEREST), 50_000)   // 80TTB
                : Math.min(p.amount(SAVINGS_INTEREST), 10_000);                          // 80TTA
        return Math.min(p.amount(DEDUCTION_80C), 1_50_000)
                + Math.min(p.amount(DEDUCTION_80D), senior ? 50_000 : 25_000)
                + Math.min(p.amount(DEDUCTION_80CCD_1B), 50_000)
                + p.amount(DEDUCTION_80E)
                + interestDeduction;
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

    /**
     * Section 87A, residents only. New regime: against slab tax only (never tax on capital gains),
     * with marginal relief above ₹12 lakh. Old regime: against slab tax and 111A tax.
     */
    private static double rebate(Rules rules, boolean resident, double totalIncome,
                                 double slabTax, double stcgTax, double specialRateTax) {
        if (!resident) return 0;
        double eligibleTax = rules.rebateMarginalRelief() ? slabTax : slabTax + stcgTax;
        if (totalIncome <= rules.rebateIncomeLimit()) {
            return Math.min(eligibleTax, rules.maxRebate());
        }
        if (rules.rebateMarginalRelief()) {
            // Tax may not exceed the income earned above the rebate limit.
            double excessTax = slabTax + specialRateTax - (totalIncome - rules.rebateIncomeLimit());
            return Math.max(0, Math.min(slabTax, excessTax));
        }
        return 0;
    }

    private static double surchargeRate(Rules rules, double totalIncome) {
        double rate = 0;
        for (int i = 0; i < rules.surchargeThresholds().length; i++) {
            if (totalIncome > rules.surchargeThresholds()[i]) rate = rules.surchargeRates()[i];
        }
        return rate;
    }

    private static double surchargeAt(double rate, double slabTax, double specialRateTax) {
        return slabTax * rate + specialRateTax * Math.min(rate, CAPITAL_GAINS_SURCHARGE_CAP);
    }

    /**
     * Surcharge with marginal relief: crossing a threshold may not cost more than the income earned
     * above it. Relief is worked out by taking the excess off slab income; when slab income is too
     * small for that (mostly capital gains), no relief is applied.
     */
    private static double surcharge(Rules rules, double totalIncome, double slabIncome,
                                    double slabTax, double specialRateTax) {
        double rate = surchargeRate(rules, totalIncome);
        if (rate == 0) return 0;
        double surcharge = surchargeAt(rate, slabTax, specialRateTax);

        double threshold = 0;
        for (double t : rules.surchargeThresholds()) {
            if (totalIncome > t) threshold = t;
        }
        double slabIncomeAtThreshold = slabIncome - (totalIncome - threshold);
        if (slabIncomeAtThreshold < 0) return surcharge;
        double slabTaxAtThreshold = slabTax(rules, slabIncomeAtThreshold);
        double totalAtThreshold = slabTaxAtThreshold + specialRateTax
                + surchargeAt(surchargeRate(rules, threshold), slabTaxAtThreshold, specialRateTax);
        double maxTotal = totalAtThreshold + (totalIncome - threshold);
        return Math.max(0, Math.min(surcharge, maxTotal - slabTax - specialRateTax));
    }
}
