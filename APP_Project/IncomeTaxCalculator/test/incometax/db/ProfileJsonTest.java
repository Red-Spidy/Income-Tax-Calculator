package incometax.db;

import incometax.tax.IncomeField;
import incometax.tax.IncomeProfile;
import incometax.tax.IncomeProfile.AgeGroup;
import incometax.tax.IncomeProfile.BusinessType;

/** Self-checking tests for {@link ProfileJson}. Run: java -cp <classes>:gson.jar incometax.db.ProfileJsonTest */
public class ProfileJsonTest {
    private static int failed = 0;

    public static void main(String[] args) {
        IncomeProfile full = IncomeProfile.empty()
                .withAmount(IncomeField.GROSS_SALARY, 12_75_000.5)
                .withAmount(IncomeField.LTCG_EQUITY, 2_00_000)
                .withAmount(IncomeField.DEDUCTION_80C, 1_50_000)
                .withAgeGroup(AgeGroup.SENIOR).withResident(false).withDirector(true).withUnlistedShares(true)
                .withForeignAssetsOrIncome(true).withHouseProperties(2).withBusinessType(BusinessType.PRESUMPTIVE);

        String json = ProfileJson.toJson(full);
        check("round trip keeps every value", ProfileJson.fromJson(json).equals(full), json);
        check("uses readable keys", json.contains("\"gross_salary\"") && json.contains("\"age_group\":\"SENIOR\""), json);
        check("zero amounts are left out", !json.contains("fd_interest"), json);
        check("empty object gives the empty profile", ProfileJson.fromJson("{}").equals(IncomeProfile.empty()), "");
        check("unknown keys are ignored",
                ProfileJson.fromJson("{\"amounts\":{\"gross_salary\":100,\"made_up\":5},\"extra\":1}")
                        .equals(IncomeProfile.salaryOnly(100)), "");

        System.out.println(failed == 0 ? "all profile JSON checks passed" : failed + " profile JSON check(s) failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name + ": " + detail);
        }
    }
}
