package incometax.tax;

import incometax.tax.IncomeProfile.AgeGroup;
import incometax.tax.IncomeProfile.BusinessType;

import static incometax.tax.IncomeField.*;

/**
 * Self-checking tests for tax on all incomes ({@link TaxCalculator#breakdown(Regime, IncomeProfile)}).
 * Expected values were worked out by hand from the FY 2026-27 rules.
 * Run: java -cp <classes> incometax.tax.TotalTaxTest  (exits 1 on any failure)
 */
public class TotalTaxTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        IncomeProfile base = IncomeProfile.empty();

        // Old regime: salary 8L -> 7.5L, savings interest 15k, 80TTA 10k -> 7,55,000
        // 12,500 + 20% of 2,55,000 = 63,500 -> +4% cess
        IncomeProfile interest = base.withAmount(GROSS_SALARY, 8_00_000).withAmount(SAVINGS_INTEREST, 15_000);
        total("old: savings interest with 80TTA", Regime.OLD, interest, 66_040);

        // Senior, old regime: pension 6L -> 5.5L, FD 60k + savings 10k, 80TTB 50k -> 5,70,000
        // 5% of 2L (3L-5L) + 20% of 70k = 10,000 + 14,000 = 24,000 -> +4% cess
        IncomeProfile senior = base.withAgeGroup(AgeGroup.SENIOR).withAmount(GROSS_SALARY, 6_00_000)
                .withAmount(FD_INTEREST, 60_000).withAmount(SAVINGS_INTEREST, 10_000);
        total("old: senior slabs with 80TTB", Regime.OLD, senior, 24_960);

        // Super senior, old regime: nothing taxed up to 5L; pension 8.5L -> 8L -> 20% of 3L
        IncomeProfile superSenior = base.withAgeGroup(AgeGroup.SUPER_SENIOR);
        total("old: super senior up to 5L is tax-free", Regime.OLD,
                superSenior.withAmount(GROSS_SALARY, 5_50_000), 0);
        total("old: super senior 8L taxable", Regime.OLD,
                superSenior.withAmount(GROSS_SALARY, 8_50_000), 62_400);

        // Let-out house: rent 3L, municipal 20k, interest 1L -> 70% of 2.8L - 1L = 96,000
        IncomeProfile letOut = base.withAmount(GROSS_SALARY, 15_75_000).withAmount(RENT_RECEIVED, 3_00_000)
                .withAmount(MUNICIPAL_TAX, 20_000).withAmount(HOME_LOAN_INTEREST, 1_00_000);
        TotalTaxBreakdown letOutNew = TaxCalculator.breakdown(Regime.NEW, letOut);
        value("let-out: house property income", letOutNew.housePropertyIncome(), 96_000);
        // New: 15L + 96k = 15,96,000 -> 20k + 40k + 15% of 3,96,000 = 1,19,400 -> +4% cess
        value("new: let-out house added to salary", letOutNew.totalTax(), 1_24_176);
        // Old: 15,25,000 + 96k = 16,21,000 -> 1,12,500 + 30% of 6,21,000 = 2,98,800 -> +4% cess
        total("old: let-out house added to salary", Regime.OLD, letOut, 3_10_752);

        // Self-occupied home loan, interest 2.5L, salary 10.5L
        IncomeProfile selfOccupied = base.withAmount(GROSS_SALARY, 10_50_000).withAmount(HOME_LOAN_INTEREST, 2_50_000);
        // Old: 10L - 2L (cap) = 8L -> 12,500 + 20% of 3L = 72,500 -> +4% cess
        total("old: self-occupied interest capped at 2L", Regime.OLD, selfOccupied, 75_400);
        // New: interest not allowed -> 9.75L -> fully rebated
        total("new: self-occupied interest ignored", Regime.NEW, selfOccupied, 0);
        value("new: self-occupied house property is 0",
                TaxCalculator.breakdown(Regime.NEW, selfOccupied).housePropertyIncome(), 0);

        // New regime with equity gains: salary 12.75L (12L taxable) + STCG 1L + LTCG 2L = 15L total
        // slab 60,000 (no rebate: total above 12L, relief not needed) + 20% of 1L + 12.5% of 75k = 89,375
        IncomeProfile gains = base.withAmount(GROSS_SALARY, 12_75_000).withAmount(STCG_EQUITY, 1_00_000)
                .withAmount(LTCG_EQUITY, 2_00_000);
        TotalTaxBreakdown gainsNew = TaxCalculator.breakdown(Regime.NEW, gains);
        value("new: total income includes capital gains", gainsNew.totalIncome(), 15_00_000);
        value("new: special-rate tax 20% + 12.5% above 1.25L", gainsNew.specialRateTax(), 29_375);
        value("new: salary + equity gains", gainsNew.totalTax(), 92_950);

        // New regime: no 87A rebate on capital gains. Salary 10.75L (10L) + STCG 1L = 11L total.
        // Slab tax 40,000 is rebated, STCG tax 20,000 is not -> +4% cess
        IncomeProfile stcgUnder12L = base.withAmount(GROSS_SALARY, 10_75_000).withAmount(STCG_EQUITY, 1_00_000);
        total("new: 87A rebate does not cover STCG tax", Regime.NEW, stcgUnder12L, 20_800);

        // Unused basic exemption is set off against STCG
        total("new: STCG within the 4L exemption is tax-free", Regime.NEW,
                base.withAmount(STCG_EQUITY, 3_00_000), 0);
        // New: STCG 5L, 4L exemption left -> 20% of 1L = 20,000 (no rebate on gains) -> +4% cess
        total("new: STCG beyond the exemption", Regime.NEW, base.withAmount(STCG_EQUITY, 5_00_000), 20_800);
        // Old: STCG 5L, 2.5L exemption left -> 50,000; total income 5L gets the 12,500 rebate -> 37,500 + cess
        total("old: STCG with exemption and 87A rebate", Regime.OLD, base.withAmount(STCG_EQUITY, 5_00_000), 39_000);

        // 80C is capped at 1.5L: salary 10.5L -> 10L - 1.5L = 8.5L -> 12,500 + 20% of 3.5L = 82,500 + cess
        total("old: 80C capped at 1.5L", Regime.OLD,
                base.withAmount(GROSS_SALARY, 10_50_000).withAmount(DEDUCTION_80C, 2_00_000), 85_800);
        total("new: 80C is ignored", Regime.NEW,
                base.withAmount(GROSS_SALARY, 13_00_000).withAmount(DEDUCTION_80C, 1_50_000), 26_000);

        // Presumptive business income 10L at slab rates, no standard deduction
        IncomeProfile business = base.withBusinessType(BusinessType.PRESUMPTIVE).withAmount(BUSINESS_INCOME, 10_00_000);
        total("new: business income 10L fully rebated", Regime.NEW, business, 0);
        total("old: business income 10L", Regime.OLD, business, 1_17_000);

        // Non-resident: no 87A rebate. Salary 12.75L -> 12L -> 60,000 + cess
        total("new: non-resident gets no rebate", Regime.NEW,
                base.withResident(false).withAmount(GROSS_SALARY, 12_75_000), 62_400);

        // Surcharge on capital gains capped at 15%: slab income 3Cr + 112A LTCG 1.0125Cr (1Cr above exemption)
        // slab 85,80,000 at 25% + LTCG tax 12,50,000 at 15% = 23,32,500 surcharge -> 1,21,62,500 + cess
        IncomeProfile rich = base.withAmount(GROSS_SALARY, 3_00_75_000).withAmount(LTCG_EQUITY, 1_01_25_000);
        TotalTaxBreakdown richNew = TaxCalculator.breakdown(Regime.NEW, rich);
        value("new: surcharge rate on gains capped at 15%", richNew.surcharge(), 23_32_500);
        value("new: very high income with gains", richNew.totalTax(), 1_26_49_000);

        // Salary-only profiles give exactly the old salary calculator's answers
        for (Regime regime : Regime.values()) {
            for (double gross : new double[]{0, 5_50_001, 13_00_000, 25_75_000, 50_85_000, 6_00_75_000}) {
                value("salary-only profile matches (" + regime + ", " + gross + ")",
                        TaxCalculator.breakdown(regime, IncomeProfile.salaryOnly(gross)).totalTax(),
                        TaxCalculator.calculateTax(regime, gross));
            }
        }

        // The parts always add up
        IncomeProfile mixed = gains.withAmount(RENT_RECEIVED, 2_40_000).withAmount(FD_INTEREST, 50_000)
                .withAmount(DEDUCTION_80C, 1_50_000).withAmount(OTHER_LTCG, 3_00_000);
        for (Regime regime : Regime.values()) {
            TotalTaxBreakdown b = TaxCalculator.breakdown(regime, mixed);
            value("parts add up (" + regime + ")",
                    b.slabTax() + b.specialRateTax() - b.rebate() + b.surcharge() + b.cess(), b.totalTax());
            value("total income adds up (" + regime + ")",
                    b.slabIncome() + b.equityShortTermGains() + b.equityLongTermGains() + b.otherLongTermGains(),
                    b.totalIncome());
        }

        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    private static void total(String name, Regime regime, IncomeProfile profile, double expectedTax) {
        value(name, TaxCalculator.breakdown(regime, profile).totalTax(), expectedTax);
    }

    private static void value(String name, double actual, double expected) {
        if (Math.abs(actual - expected) < 0.005) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.printf("FAIL  %s: expected %.2f but got %.2f%n", name, expected, actual);
        }
    }
}
