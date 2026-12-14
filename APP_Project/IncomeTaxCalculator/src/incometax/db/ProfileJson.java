package incometax.db;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import incometax.tax.IncomeField;
import incometax.tax.IncomeProfile;
import incometax.tax.IncomeProfile.AgeGroup;
import incometax.tax.IncomeProfile.BusinessType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Converts an {@link IncomeProfile} to and from JSON. Used to store profiles in MySQL and to show
 * them to the AI assistant. Amounts use {@link IncomeField#key()}; zero amounts are left out.
 */
public final class ProfileJson {
    private ProfileJson() {
    }

    public static JsonObject toJsonObject(IncomeProfile p) {
        JsonObject json = new JsonObject();
        json.addProperty("age_group", p.ageGroup().name());
        json.addProperty("resident", p.resident());
        json.addProperty("director", p.director());
        json.addProperty("unlisted_shares", p.unlistedShares());
        json.addProperty("foreign_assets_or_income", p.foreignAssetsOrIncome());
        json.addProperty("house_properties", p.houseProperties());
        json.addProperty("business_type", p.businessType().name());
        JsonObject amounts = new JsonObject();
        for (Map.Entry<IncomeField, Double> entry : p.amounts().entrySet()) {
            amounts.addProperty(entry.getKey().key(), entry.getValue());
        }
        json.add("amounts", amounts);
        return json;
    }

    public static String toJson(IncomeProfile p) {
        return toJsonObject(p).toString();
    }

    /** Reads a profile; missing values take the defaults of {@link IncomeProfile#empty()}. */
    public static IncomeProfile fromJson(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        IncomeProfile defaults = IncomeProfile.empty();
        Map<IncomeField, Double> amounts = new EnumMap<>(IncomeField.class);
        if (json.has("amounts")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("amounts").entrySet()) {
                IncomeField field = IncomeField.fromKey(entry.getKey());
                if (field != null) amounts.put(field, entry.getValue().getAsDouble());
            }
        }
        return new IncomeProfile(amounts,
                json.has("age_group") ? AgeGroup.valueOf(json.get("age_group").getAsString()) : defaults.ageGroup(),
                bool(json, "resident", defaults.resident()),
                bool(json, "director", defaults.director()),
                bool(json, "unlisted_shares", defaults.unlistedShares()),
                bool(json, "foreign_assets_or_income", defaults.foreignAssetsOrIncome()),
                json.has("house_properties") ? json.get("house_properties").getAsInt() : defaults.houseProperties(),
                json.has("business_type") ? BusinessType.valueOf(json.get("business_type").getAsString())
                        : defaults.businessType());
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.get(key).getAsBoolean() : fallback;
    }
}
