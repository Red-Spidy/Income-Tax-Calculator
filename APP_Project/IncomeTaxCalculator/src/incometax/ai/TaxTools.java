package incometax.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import incometax.db.ProfileJson;
import incometax.tax.IncomeField;
import incometax.tax.IncomeProfile;
import incometax.tax.ItrAdvisor;
import incometax.tax.ItrSuggestion;
import incometax.tax.Regime;
import incometax.tax.TaxCalculator;
import incometax.tax.TotalTaxBreakdown;

import java.util.Map;
import java.util.function.Supplier;

/**
 * The functions Gemini can call. Every figure comes from the Java tax code, so the assistant never
 * has to guess a number. The person's name is never included.
 */
public final class TaxTools {
    private final Supplier<IncomeProfile> currentProfile;

    /** @param currentProfile returns what is entered on the page right now */
    public TaxTools(Supplier<IncomeProfile> currentProfile) {
        this.currentProfile = currentProfile;
    }

    /** Gemini function declarations (OpenAPI-style schema, as the generateContent API expects). */
    public JsonArray declarations() {
        JsonArray declarations = new JsonArray();
        declarations.add(declaration("get_income_profile",
                "Returns the incomes, deductions and yes/no details the user has entered on the page, "
                        + "with each field's on-screen label. Call this before giving personal advice.", null));
        declarations.add(declaration("calculate_tax",
                "Calculates the user's tax for FY 2026-27 under both the new and old regimes from what is "
                        + "entered on the page, step by step, and says which regime is cheaper.", null));

        JsonObject change = object();
        change.getAsJsonObject("properties").add("field", stringEnum(
                "Key of the field to change, from get_income_profile or explain_field.", fieldKeys()));
        change.getAsJsonObject("properties").add("amount", schema("NUMBER",
                "The new yearly amount in rupees for this field (the total, not an increase)."));
        change.add("required", array("field", "amount"));
        JsonObject changes = schema("ARRAY", "Fields to change and their new amounts.");
        changes.add("items", change);
        JsonObject whatIfParams = object();
        whatIfParams.getAsJsonObject("properties").add("changes", changes);
        whatIfParams.add("required", array("changes"));
        declarations.add(declaration("what_if",
                "Recalculates tax under both regimes with some amounts changed, e.g. investing more in 80C or "
                        + "NPS, and returns the tax before and after and the saving. Use it to put a rupee figure "
                        + "on every tax-saving suggestion.", whatIfParams));

        declarations.add(declaration("suggest_itr_form",
                "Returns the ITR form (ITR-1, ITR-2, ITR-3 or ITR-4) the user should file, the reasons, and a "
                        + "note that the forms for FY 2026-27 are provisional.", null));

        JsonObject explainParams = object();
        explainParams.getAsJsonObject("properties").add("field", schema("STRING",
                "The field's key or its on-screen label, e.g. '80C investments'."));
        explainParams.add("required", array("field"));
        declarations.add(declaration("explain_field",
                "Explains what to enter in a field on the page. With an unknown field, lists all fields.",
                explainParams));
        return declarations;
    }

    /** Runs one tool. Problems come back as {"error": ...} so the model can recover. */
    public JsonObject call(String name, JsonObject args) {
        try {
            return switch (name) {
                case "get_income_profile" -> profileView(currentProfile.get());
                case "calculate_tax" -> taxComparison(currentProfile.get());
                case "what_if" -> whatIf(args);
                case "suggest_itr_form" -> itr(currentProfile.get());
                case "explain_field" -> explain(args.has("field") ? args.get("field").getAsString() : "");
                default -> error("Unknown tool: " + name);
            };
        } catch (RuntimeException e) {
            return error(e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    private static JsonObject profileView(IncomeProfile p) {
        JsonObject view = ProfileJson.toJsonObject(p);
        view.addProperty("age_group", p.ageGroup().label());
        view.addProperty("business_type", p.businessType().label());
        JsonObject amounts = new JsonObject();
        for (Map.Entry<IncomeField, Double> entry : p.amounts().entrySet()) {
            JsonObject field = new JsonObject();
            field.addProperty("label", entry.getKey().label());
            field.addProperty("section", entry.getKey().section().title());
            field.addProperty("amount", entry.getValue());
            amounts.add(entry.getKey().key(), field);
        }
        view.add("amounts", amounts);
        view.addProperty("note", "Fields not listed in amounts are 0.");
        return view;
    }

    private static JsonObject taxComparison(IncomeProfile p) {
        TotalTaxBreakdown newRegime = TaxCalculator.breakdown(Regime.NEW, p);
        TotalTaxBreakdown oldRegime = TaxCalculator.breakdown(Regime.OLD, p);
        JsonObject result = new JsonObject();
        result.addProperty("financial_year", TaxCalculator.FINANCIAL_YEAR);
        result.add("new_regime", breakdownJson(newRegime));
        result.add("old_regime", breakdownJson(oldRegime));
        double saving = oldRegime.totalTax() - newRegime.totalTax();
        result.addProperty("cheaper_regime", Math.abs(saving) < 0.5 ? "same" : saving > 0 ? "new" : "old");
        result.addProperty("yearly_saving_with_cheaper_regime", round(Math.abs(saving)));
        return result;
    }

    private static JsonObject breakdownJson(TotalTaxBreakdown b) {
        JsonObject json = new JsonObject();
        json.addProperty("salary_after_standard_deduction_and_hra", round(b.salaryIncome()));
        json.addProperty("standard_deduction", round(b.standardDeduction()));
        json.addProperty("hra_exemption", round(b.hraExemption()));
        json.addProperty("house_property_income", round(b.housePropertyIncome()));
        json.addProperty("other_sources_income", round(b.otherSourcesIncome()));
        json.addProperty("business_income", round(b.businessIncome()));
        json.addProperty("deductions_allowed", round(b.deductions()));
        json.addProperty("income_taxed_at_slab_rates", round(b.slabIncome()));
        json.addProperty("capital_gains_at_special_rates",
                round(b.equityShortTermGains() + b.equityLongTermGains() + b.otherLongTermGains()));
        json.addProperty("total_income", round(b.totalIncome()));
        json.addProperty("slab_tax", round(b.slabTax()));
        json.addProperty("special_rate_tax", round(b.specialRateTax()));
        json.addProperty("rebate_87a", round(b.rebate()));
        json.addProperty("surcharge", round(b.surcharge()));
        json.addProperty("cess", round(b.cess()));
        json.addProperty("total_tax", round(b.totalTax()));
        return json;
    }

    private JsonObject whatIf(JsonObject args) {
        IncomeProfile before = currentProfile.get();
        IncomeProfile after = before;
        JsonArray applied = new JsonArray();
        for (JsonElement element : args.has("changes") ? args.getAsJsonArray("changes") : new JsonArray()) {
            JsonObject change = element.getAsJsonObject();
            String key = change.get("field").getAsString();
            IncomeField field = IncomeField.fromKey(key);
            if (field == null) return error("Unknown field '" + key + "'. Call explain_field to list the fields.");
            double amount = change.get("amount").getAsDouble();
            after = after.withAmount(field, amount);
            applied.add(field.label() + ": " + round(before.amount(field)) + " -> " + round(amount));
        }
        JsonObject result = new JsonObject();
        result.add("changes_applied", applied);
        for (Regime regime : Regime.values()) {
            double taxBefore = TaxCalculator.breakdown(regime, before).totalTax();
            double taxAfter = TaxCalculator.breakdown(regime, after).totalTax();
            JsonObject regimeResult = new JsonObject();
            regimeResult.addProperty("tax_before", round(taxBefore));
            regimeResult.addProperty("tax_after", round(taxAfter));
            regimeResult.addProperty("saving", round(taxBefore - taxAfter));
            result.add(regime == Regime.NEW ? "new_regime" : "old_regime", regimeResult);
        }
        result.addProperty("note", "Changes are hypothetical; nothing on the page was changed.");
        return result;
    }

    private static JsonObject itr(IncomeProfile p) {
        ItrSuggestion suggestion = ItrAdvisor.suggest(p);
        JsonObject result = new JsonObject();
        result.addProperty("form", suggestion.form());
        JsonArray reasons = new JsonArray();
        suggestion.reasons().forEach(reasons::add);
        result.add("reasons", reasons);
        result.addProperty("note", ItrSuggestion.PROVISIONAL_NOTE);
        return result;
    }

    private static JsonObject explain(String query) {
        String wanted = query.trim().toLowerCase();
        for (IncomeField field : IncomeField.values()) {
            if (field.key().equals(wanted) || field.label().toLowerCase().equals(wanted)) {
                JsonObject result = new JsonObject();
                result.addProperty("key", field.key());
                result.addProperty("label", field.label());
                result.addProperty("section", field.section().title());
                result.addProperty("help", field.help());
                return result;
            }
        }
        JsonObject result = new JsonObject();
        result.addProperty("error", "No field called '" + query + "'. These are the fields:");
        JsonArray all = new JsonArray();
        for (IncomeField field : IncomeField.values()) {
            all.add(field.key() + " = \"" + field.label() + "\" (" + field.section().title() + ")");
        }
        result.add("fields", all);
        return result;
    }

    // ---- small JSON helpers ----

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private static JsonObject error(String message) {
        JsonObject error = new JsonObject();
        error.addProperty("error", message);
        return error;
    }

    private static JsonObject declaration(String name, String description, JsonObject parameters) {
        JsonObject declaration = new JsonObject();
        declaration.addProperty("name", name);
        declaration.addProperty("description", description);
        if (parameters != null) declaration.add("parameters", parameters);
        return declaration;
    }

    private static JsonObject schema(String type, String description) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", type);
        schema.addProperty("description", description);
        return schema;
    }

    private static JsonObject object() {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "OBJECT");
        schema.add("properties", new JsonObject());
        return schema;
    }

    private static JsonObject stringEnum(String description, String[] values) {
        JsonObject schema = schema("STRING", description);
        schema.addProperty("format", "enum");
        schema.add("enum", array(values));
        return schema;
    }

    private static JsonArray array(String... values) {
        JsonArray array = new JsonArray();
        for (String value : values) array.add(value);
        return array;
    }

    private static String[] fieldKeys() {
        IncomeField[] fields = IncomeField.values();
        String[] keys = new String[fields.length];
        for (int i = 0; i < fields.length; i++) keys[i] = fields[i].key();
        return keys;
    }
}
