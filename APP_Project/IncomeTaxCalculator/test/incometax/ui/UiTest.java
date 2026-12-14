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

        // Chat formatting
        html("plain text", "Hello", "Hello");
        html("bold and italic", "**80C** saves *tax*", "<b>80C</b> saves <i>tax</i>");
        html("HTML is escaped", "a <script> & b", "a &lt;script&gt; &amp; b");
        html("bullet list", "Tips:\n* PPF\n- NPS", "Tips:<br><ul><li>PPF</li><li>NPS</li></ul>");
        html("numbered list", "1. First\n2. Second", "<ol><li>First</li><li>Second</li></ol>");
        html("heading", "## Summary", "<b>Summary</b>");
        html("code", "Set `gemini.apiKey`", "Set <code>gemini.apiKey</code>");

        System.out.println(failed == 0 ? "all rupee and chat-format checks passed" : failed + " check(s) failed");
        if (failed > 0) System.exit(1);
    }

    private static void html(String name, String markdown, String expected) {
        String actual = ChatPanel.toHtml(markdown);
        if (actual.equals(expected)) {
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name + ": expected " + expected + " but got " + actual);
        }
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
