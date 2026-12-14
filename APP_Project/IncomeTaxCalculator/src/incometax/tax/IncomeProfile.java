package incometax.tax;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Everything about one person's year that affects their tax and ITR form: an amount for each
 * {@link IncomeField} (missing means 0) plus a few yes/no facts. Immutable; use the with... methods
 * to get a changed copy.
 */
public record IncomeProfile(
        Map<IncomeField, Double> amounts,
        AgeGroup ageGroup,
        boolean resident,
        boolean director,
        boolean unlistedShares,
        boolean foreignAssetsOrIncome,
        int houseProperties,
        BusinessType businessType) {

    public enum AgeGroup {
        BELOW_60("Below 60"),
        SENIOR("60 to 79"),
        SUPER_SENIOR("80 or above");

        private final String label;

        AgeGroup(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum BusinessType {
        NONE("No business income"),
        PRESUMPTIVE("Presumptive (44AD / 44ADA)"),
        REGULAR("Regular (keeps books of account)");

        private final String label;

        BusinessType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public IncomeProfile {
        EnumMap<IncomeField, Double> copy = new EnumMap<>(IncomeField.class);
        for (Map.Entry<IncomeField, Double> entry : amounts.entrySet()) {
            double value = entry.getValue() == null ? 0 : entry.getValue();
            if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
                throw new IllegalArgumentException(
                        entry.getKey().label() + " must be a non-negative number: " + entry.getValue());
            }
            if (value != 0) copy.put(entry.getKey(), value);
        }
        amounts = Collections.unmodifiableMap(copy);
        if (ageGroup == null) throw new IllegalArgumentException("Age group is required");
        if (businessType == null) throw new IllegalArgumentException("Business type is required");
        if (houseProperties < 0) throw new IllegalArgumentException("House properties cannot be negative");
    }

    /** A resident below 60 with no income and no special circumstances. */
    public static IncomeProfile empty() {
        return new IncomeProfile(Map.of(), AgeGroup.BELOW_60, true, false, false, false, 0, BusinessType.NONE);
    }

    /** A resident below 60 whose only income is a salary. */
    public static IncomeProfile salaryOnly(double grossSalary) {
        return empty().withAmount(IncomeField.GROSS_SALARY, grossSalary);
    }

    public double amount(IncomeField field) {
        return amounts.getOrDefault(field, 0.0);
    }

    public IncomeProfile withAmount(IncomeField field, double value) {
        EnumMap<IncomeField, Double> changed = new EnumMap<>(IncomeField.class);
        changed.putAll(amounts);
        changed.put(field, value);
        return new IncomeProfile(changed, ageGroup, resident, director, unlistedShares, foreignAssetsOrIncome,
                houseProperties, businessType);
    }

    public IncomeProfile withAgeGroup(AgeGroup value) {
        return new IncomeProfile(amounts, value, resident, director, unlistedShares, foreignAssetsOrIncome,
                houseProperties, businessType);
    }

    public IncomeProfile withResident(boolean value) {
        return new IncomeProfile(amounts, ageGroup, value, director, unlistedShares, foreignAssetsOrIncome,
                houseProperties, businessType);
    }

    public IncomeProfile withDirector(boolean value) {
        return new IncomeProfile(amounts, ageGroup, resident, value, unlistedShares, foreignAssetsOrIncome,
                houseProperties, businessType);
    }

    public IncomeProfile withUnlistedShares(boolean value) {
        return new IncomeProfile(amounts, ageGroup, resident, director, value, foreignAssetsOrIncome,
                houseProperties, businessType);
    }

    public IncomeProfile withForeignAssetsOrIncome(boolean value) {
        return new IncomeProfile(amounts, ageGroup, resident, director, unlistedShares, value,
                houseProperties, businessType);
    }

    public IncomeProfile withHouseProperties(int value) {
        return new IncomeProfile(amounts, ageGroup, resident, director, unlistedShares, foreignAssetsOrIncome,
                value, businessType);
    }

    public IncomeProfile withBusinessType(BusinessType value) {
        return new IncomeProfile(amounts, ageGroup, resident, director, unlistedShares, foreignAssetsOrIncome,
                houseProperties, value);
    }
}
