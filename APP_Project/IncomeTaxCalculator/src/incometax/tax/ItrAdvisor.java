package incometax.tax;

import java.util.ArrayList;
import java.util.List;

import static incometax.tax.IncomeField.*;

/**
 * Picks the ITR form from a person's incomes, using the current ITR-1 to ITR-4 eligibility rules.
 * The FY 2026-27 forms under the Income-tax Act 2025 are not notified yet, so these rules are
 * provisional (see {@link ItrSuggestion#PROVISIONAL_NOTE}).
 */
public final class ItrAdvisor {
    static final double SIMPLE_FORM_INCOME_LIMIT = 50_00_000;
    static final double SIMPLE_FORM_LTCG_LIMIT = 1_25_000;
    static final double SIMPLE_FORM_AGRICULTURAL_LIMIT = 5_000;
    /** Verify when the FY 2026-27 forms are notified: reports suggest ITR-1 may allow two houses. */
    static final int SIMPLE_FORM_MAX_HOUSE_PROPERTIES = 1;

    private ItrAdvisor() {
    }

    public static ItrSuggestion suggest(IncomeProfile p) {
        // Total income under the regime the person would pick: the cheaper one.
        TotalTaxBreakdown newRegime = TaxCalculator.breakdown(Regime.NEW, p);
        TotalTaxBreakdown oldRegime = TaxCalculator.breakdown(Regime.OLD, p);
        double totalIncome = (oldRegime.totalTax() < newRegime.totalTax() ? oldRegime : newRegime).totalIncome();

        // Anything here rules out the simple forms ITR-1 and ITR-4.
        List<String> blockers = new ArrayList<>();
        if (!p.resident()) blockers.add("You are not a resident; ITR-1 and ITR-4 are for residents only.");
        if (totalIncome > SIMPLE_FORM_INCOME_LIMIT) blockers.add("Your total income is above ₹50 lakh.");
        if (p.director()) blockers.add("You are a director of a company.");
        if (p.unlistedShares()) blockers.add("You held unlisted equity shares during the year.");
        if (p.foreignAssetsOrIncome()) blockers.add("You have foreign assets or foreign income.");
        if (p.amount(STCG_EQUITY) > 0) blockers.add("You have short-term capital gains on shares or equity funds.");
        if (p.amount(OTHER_STCG) > 0 || p.amount(OTHER_LTCG) > 0) {
            blockers.add("You have capital gains on assets other than listed shares or equity funds.");
        }
        if (p.amount(LTCG_EQUITY) > SIMPLE_FORM_LTCG_LIMIT) {
            blockers.add("Your long-term gains on shares are above ₹1.25 lakh.");
        }
        if (houseCount(p) > SIMPLE_FORM_MAX_HOUSE_PROPERTIES) blockers.add("You have more than one house property.");
        if (p.amount(AGRICULTURAL_INCOME) > SIMPLE_FORM_AGRICULTURAL_LIMIT) {
            blockers.add("Your agricultural income is above ₹5,000.");
        }

        List<String> reasons = new ArrayList<>();
        return switch (p.businessType()) {
            case REGULAR -> {
                reasons.add("You have business or professional income that is not presumptive.");
                yield new ItrSuggestion("ITR-3", reasons);
            }
            case PRESUMPTIVE -> {
                if (blockers.isEmpty()) {
                    reasons.add("Your business income is presumptive (44AD / 44ADA) and nothing rules out ITR-4.");
                    yield new ItrSuggestion("ITR-4", reasons);
                }
                reasons.add("You have presumptive business income, but ITR-4 cannot be used because:");
                reasons.addAll(blockers);
                yield new ItrSuggestion("ITR-3", reasons);
            }
            case NONE -> {
                if (blockers.isEmpty()) {
                    reasons.add("Your income is from salary or pension, at most one house property and other "
                            + "sources such as interest, and your total income is within ₹50 lakh.");
                    yield new ItrSuggestion("ITR-1", reasons);
                }
                reasons.addAll(blockers);
                yield new ItrSuggestion("ITR-2", reasons);
            }
        };
    }

    /** Houses declared, counting at least one when rent or home-loan interest was entered. */
    private static int houseCount(IncomeProfile p) {
        boolean hasHouseIncome = p.amount(RENT_RECEIVED) > 0 || p.amount(HOME_LOAN_INTEREST) > 0;
        return Math.max(p.houseProperties(), hasHouseIncome ? 1 : 0);
    }
}
