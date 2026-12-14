package incometax.tax;

import incometax.tax.IncomeProfile.BusinessType;

import static incometax.tax.IncomeField.*;

/**
 * Self-checking tests for {@link ItrAdvisor}.
 * Run: java -cp <classes> incometax.tax.ItrAdvisorTest  (exits 1 on any failure)
 */
public class ItrAdvisorTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        IncomeProfile salary = IncomeProfile.salaryOnly(12_00_000);

        check("salary only", salary, "ITR-1");
        check("salary + savings interest + one house", salary.withAmount(SAVINGS_INTEREST, 20_000)
                .withHouseProperties(1).withAmount(RENT_RECEIVED, 2_00_000), "ITR-1");
        check("LTCG on shares within 1.25L", salary.withAmount(LTCG_EQUITY, 1_00_000), "ITR-1");
        check("LTCG on shares above 1.25L", salary.withAmount(LTCG_EQUITY, 2_00_000), "ITR-2");
        check("any STCG on shares", salary.withAmount(STCG_EQUITY, 1_000), "ITR-2");
        check("other capital gains", salary.withAmount(OTHER_LTCG, 50_000), "ITR-2");
        check("income above 50L", IncomeProfile.salaryOnly(60_00_000), "ITR-2");
        check("director of a company", salary.withDirector(true), "ITR-2");
        check("unlisted shares", salary.withUnlistedShares(true), "ITR-2");
        check("foreign assets or income", salary.withForeignAssetsOrIncome(true), "ITR-2");
        check("non-resident", salary.withResident(false), "ITR-2");
        check("two house properties", salary.withHouseProperties(2), "ITR-2");
        check("agricultural income above 5,000", salary.withAmount(AGRICULTURAL_INCOME, 10_000), "ITR-2");

        IncomeProfile presumptive = salary.withBusinessType(BusinessType.PRESUMPTIVE).withAmount(BUSINESS_INCOME, 8_00_000);
        check("presumptive business", presumptive, "ITR-4");
        check("presumptive business, income above 50L",
                presumptive.withAmount(BUSINESS_INCOME, 45_00_000), "ITR-3");
        check("presumptive business with STCG", presumptive.withAmount(STCG_EQUITY, 10_000), "ITR-3");
        check("regular business", salary.withBusinessType(BusinessType.REGULAR).withAmount(BUSINESS_INCOME, 5_00_000),
                "ITR-3");

        ItrSuggestion withReasons = ItrAdvisor.suggest(salary.withAmount(STCG_EQUITY, 1_000).withDirector(true));
        boolean mentionsBoth = withReasons.reasons().stream().anyMatch(r -> r.contains("short-term"))
                && withReasons.reasons().stream().anyMatch(r -> r.contains("director"));
        record("reasons list every rule that applies", mentionsBoth, String.valueOf(withReasons.reasons()));
        record("ITR-1 has a reason too", !ItrAdvisor.suggest(salary).reasons().isEmpty(), "no reasons");

        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, IncomeProfile profile, String expectedForm) {
        ItrSuggestion suggestion = ItrAdvisor.suggest(profile);
        record(name + " -> " + expectedForm, suggestion.form().equals(expectedForm),
                "got " + suggestion.form() + " " + suggestion.reasons());
    }

    private static void record(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name + ": " + detail);
        }
    }
}
