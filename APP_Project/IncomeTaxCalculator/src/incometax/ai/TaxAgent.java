package incometax.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import incometax.tax.TaxCalculator;

/**
 * The tax assistant: a Gemini model that answers by calling {@link TaxTools}. Each question runs an
 * agent loop: send the conversation, run any functions the model asks for, send back the results,
 * and repeat until the model answers in text. The model's turns are kept exactly as received,
 * because Gemini requires its thought signatures back unchanged.
 */
public class TaxAgent {
    static final int MAX_STEPS = 8;

    static final String SYSTEM_INSTRUCTION = """
            You are the assistant inside an Indian income tax calculator app for %s (assessment year 2027-28), \
            for individual taxpayers.
            - Get every number from the tools. Never estimate tax yourself: call calculate_tax, and use what_if \
            to put a rupee figure on each suggestion.
            - Before personal advice, call get_income_profile to see what the user entered. If an important \
            amount is missing, say which field to fill in.
            - For the ITR form, call suggest_itr_form and repeat its note that the %s forms are provisional.
            - When helping with the form, call explain_field and refer to fields by their on-screen labels.
            - Old-regime deductions (80C, 80D, NPS 80CCD(1B), home-loan interest, HRA) do not reduce tax in \
            the new regime; say so when relevant.
            - Be brief and practical: short paragraphs or bullet points, amounts in rupees with Indian digit \
            grouping (e.g. Rs 1,50,000).
            - End advice with one line saying this is general information, not professional tax advice.
            - Politely decline questions unrelated to Indian personal income tax.""".formatted(
            TaxCalculator.FINANCIAL_YEAR, TaxCalculator.FINANCIAL_YEAR);

    private final GeminiClient client;
    private final TaxTools tools;
    private final JsonArray history = new JsonArray();

    public TaxAgent(GeminiClient client, TaxTools tools) {
        this.client = client;
        this.tools = tools;
    }

    /** Asks one question, letting the model call tools as needed, and returns its text answer. */
    public synchronized String ask(String question) throws GeminiException {
        int turnStart = history.size();
        history.add(textContent("user", question));
        try {
            for (int step = 0; step < MAX_STEPS; step++) {
                JsonObject modelTurn = client.generate(request());
                if (!modelTurn.has("role")) modelTurn.addProperty("role", "model");
                history.add(modelTurn);

                JsonArray results = new JsonArray();
                for (JsonElement part : modelTurn.getAsJsonArray("parts")) {
                    JsonObject call = part.getAsJsonObject().getAsJsonObject("functionCall");
                    if (call != null) results.add(functionResponse(call));
                }
                if (results.isEmpty()) return text(modelTurn);

                JsonObject toolTurn = new JsonObject();
                toolTurn.addProperty("role", "user");
                toolTurn.add("parts", results);
                history.add(toolTurn);
            }
            throw new GeminiException("The assistant took too many steps without answering. Try a simpler question.");
        } catch (GeminiException e) {
            // Drop the unfinished turn so the conversation stays valid for the next question.
            while (history.size() > turnStart) history.remove(history.size() - 1);
            throw e;
        }
    }

    /** Starts a new conversation. */
    public synchronized void reset() {
        while (!history.isEmpty()) history.remove(history.size() - 1);
    }

    private JsonObject request() {
        JsonObject request = new JsonObject();
        JsonObject system = new JsonObject();
        JsonArray systemParts = new JsonArray();
        JsonObject systemText = new JsonObject();
        systemText.addProperty("text", SYSTEM_INSTRUCTION);
        systemParts.add(systemText);
        system.add("parts", systemParts);
        request.add("systemInstruction", system);
        request.add("contents", history);
        JsonArray toolList = new JsonArray();
        JsonObject functions = new JsonObject();
        functions.add("functionDeclarations", tools.declarations());
        toolList.add(functions);
        request.add("tools", toolList);
        return request;
    }

    private JsonObject functionResponse(JsonObject call) {
        String name = call.get("name").getAsString();
        JsonObject args = call.has("args") && call.get("args").isJsonObject() ? call.getAsJsonObject("args")
                : new JsonObject();
        JsonObject response = new JsonObject();
        response.addProperty("name", name);
        response.add("response", tools.call(name, args));
        if (call.has("id")) response.add("id", call.get("id"));
        JsonObject part = new JsonObject();
        part.add("functionResponse", response);
        return part;
    }

    private static JsonObject textContent(String role, String text) {
        JsonObject content = new JsonObject();
        content.addProperty("role", role);
        JsonArray parts = new JsonArray();
        JsonObject part = new JsonObject();
        part.addProperty("text", text);
        parts.add(part);
        content.add("parts", parts);
        return content;
    }

    /** The visible text of a model turn, leaving out any thought summaries. */
    private static String text(JsonObject modelTurn) {
        StringBuilder text = new StringBuilder();
        for (JsonElement element : modelTurn.getAsJsonArray("parts")) {
            JsonObject part = element.getAsJsonObject();
            boolean thought = part.has("thought") && part.get("thought").getAsBoolean();
            if (part.has("text") && !thought) text.append(part.get("text").getAsString());
        }
        return text.isEmpty() ? "(The assistant gave no answer. Try asking again.)" : text.toString().trim();
    }
}
