package incometax.tax;

/**
 * Self-checking tests for {@link TaxCalculator} (no test framework needed).
 * Expected values were worked out by hand from the FY 2026-27 rules.
 * Run: java -cp <classes> incometax.tax.TaxCalculatorTest  (exits 1 on any failure)
 */
public class TaxCalculatorTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        // ---- New regime: std deduction 75,000; slabs 4/8/12/16/20/24L; 87A rebate up to 12L ----
        check("new: zero income", Regime.NEW, 0, 0);
        check("new: income below standard deduction", Regime.NEW, 50_000, 0);
        check("new: 12.75L salary -> 12L taxable, fully rebated", Regime.NEW, 12_75_000, 0);
        // taxable 12.25L: slab tax 63,750 -> marginal relief caps at 25,000 -> +4% cess
        check("new: 87A marginal relief just above 12L", Regime.NEW, 13_00_000, 26_000);
        // taxable 15L: 20,000 + 40,000 + 45,000 = 1,05,000 -> +4% cess
        check("new: 15L taxable", Regime.NEW, 15_75_000, 1_09_200);
        // taxable 25L: 20k+40k+60k+80k+1L+30k = 3,30,000 -> +4% cess
        check("new: 25L taxable (top slab)", Regime.NEW, 25_75_000, 3_43_200);
        // taxable 60L: 13,80,000 + 10% surcharge = 15,18,000 -> +4% cess
        check("new: 10% surcharge above 50L", Regime.NEW, 60_75_000, 15_78_720);
        // taxable 50.1L: 10,83,000 + 10% = 11,91,300, relief caps at 10,80,000 + 10,000 -> +4% cess
        check("new: surcharge marginal relief just above 50L", Regime.NEW, 50_85_000, 11_33_600);
        // taxable 6Cr: 1,75,80,000 + surcharge capped at 25% = 2,19,75,000 -> +4% cess
        check("new: surcharge capped at 25% above 5Cr", Regime.NEW, 6_00_75_000, 2_28_54_000);

        // ---- Old regime: std deduction 50,000; slabs 2.5/5/10L; 87A rebate up to 5L ----
        check("old: zero income", Regime.OLD, 0, 0);
        check("old: 5.5L salary -> 5L taxable, fully rebated", Regime.OLD, 5_50_000, 0);
        // taxable 5,00,001: 12,500.20, no rebate, no marginal relief -> +4% cess
        check("old: 1 rupee above rebate limit", Regime.OLD, 5_50_001, 13_000.21);
        // taxable 10L: 12,500 + 1,00,000 = 1,12,500 -> +4% cess
        check("old: 10L taxable", Regime.OLD, 10_50_000, 1_17_000);
        // taxable 20L: 1,12,500 + 3,00,000 = 4,12,500 -> +4% cess
        check("old: 20L taxable", Regime.OLD, 20_50_000, 4_29_000);
        // taxable 6Cr: 1,78,12,500 + 37% surcharge = 2,44,03,125 -> +4% cess
        check("old: 37% surcharge above 5Cr", Regime.OLD, 6_00_50_000, 2_53_79_250);

        // ---- Breakdown parts ----
        TaxBreakdown b = TaxCalculator.breakdown(Regime.NEW, 13_00_000);
        checkValue("new 13L: standard deduction", b.standardDeduction(), 75_000);
        checkValue("new 13L: taxable income", b.taxableIncome(), 12_25_000);
        checkValue("new 13L: slab tax", b.slabTax(), 63_750);
        checkValue("new 13L: rebate (marginal relief)", b.rebate(), 38_750);
        checkValue("new 13L: surcharge", b.surcharge(), 0);
        checkValue("new 13L: cess", b.cess(), 1_000);
        checkValue("new 13L: total", b.totalTax(), 26_000);
        checkValue("new 13L: monthly tax", b.monthlyTax(), 26_000 / 12.0);
        checkValue("new 13L: effective rate %", b.effectiveRatePercent(), 2.0);
        checkValue("new 50.85L: surcharge after marginal relief",
                TaxCalculator.breakdown(Regime.NEW, 50_85_000).surcharge(), 7_000);
        checkValue("old 5.5L: full rebate", TaxCalculator.breakdown(Regime.OLD, 5_50_000).rebate(), 12_500);
        checkValue("zero income: effective rate", TaxCalculator.breakdown(Regime.NEW, 0).effectiveRatePercent(), 0);
        for (Regime regime : Regime.values()) {
            for (double gross : new double[]{0, 5_50_001, 13_00_000, 50_85_000, 6_00_75_000}) {
                TaxBreakdown x = TaxCalculator.breakdown(regime, gross);
                checkValue("parts add up (" + regime + ", " + gross + ")",
                        x.slabTax() - x.rebate() + x.surcharge() + x.cess(), x.totalTax());
            }
        }

        // ---- Invalid input ----
        expectRejected("negative income", -1);
        expectRejected("NaN income", Double.NaN);
        expectRejected("infinite income", Double.POSITIVE_INFINITY);

        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, Regime regime, double grossIncome, double expectedTax) {
        double actual = TaxCalculator.calculateTax(regime, grossIncome);
        if (Math.abs(actual - expectedTax) < 0.005) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.printf("FAIL  %s: expected %.2f but got %.2f%n", name, expectedTax, actual);
        }
    }

    private static void checkValue(String name, double actual, double expected) {
        if (Math.abs(actual - expected) < 0.005) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.printf("FAIL  %s: expected %.2f but got %.2f%n", name, expected, actual);
        }
    }

    private static void expectRejected(String name, double grossIncome) {
        for (Regime regime : Regime.values()) {
            try {
                TaxCalculator.calculateTax(regime, grossIncome);
                failed++;
                System.out.printf("FAIL  %s (%s): expected IllegalArgumentException%n", name, regime);
            } catch (IllegalArgumentException expected) {
                passed++;
                System.out.printf("PASS  %s (%s) rejected%n", name, regime);
            }
        }
    }
}
