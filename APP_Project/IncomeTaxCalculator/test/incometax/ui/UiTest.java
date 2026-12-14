package incometax.ui;

/** Self-checking tests for the rupee formatter. Run: java -cp <classes> incometax.ui.UiTest */
public class UiTest {
    private static int failed = 0;

    public static void main(String[] args) {
        check(0, "₹0");
        check(999, "₹999");
        check(1_000, "₹1,000");
        check(1_00_000, "₹1,00,000");
        check(12_75_000, "₹12,75,000");
        check(2_28_54_000, "₹2,28,54,000");
        check(13_000.21, "₹13,000");
        check(13_000.5, "₹13,001");
        check(-1_12_450, "-₹1,12,450");
        System.out.println(failed == 0 ? "all rupee checks passed" : failed + " rupee check(s) failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(double amount, String expected) {
        String actual = Ui.rupees(amount);
        if (actual.equals(expected)) {
            System.out.println("PASS  " + amount + " -> " + actual);
        } else {
            failed++;
            System.out.println("FAIL  " + amount + ": expected " + expected + " but got " + actual);
        }
    }
}
