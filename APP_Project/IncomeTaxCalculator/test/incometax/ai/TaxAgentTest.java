package incometax.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import incometax.tax.IncomeField;
import incometax.tax.IncomeProfile;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Self-checking tests for the Gemini agent loop and its tools, against a fake Gemini server.
 * Run: java -cp <classes>:gson.jar incometax.ai.TaxAgentTest  (exits 1 on any failure)
 */
public class TaxAgentTest {
    private static int failed = 0;

    /** Answers with scripted responses and remembers every request. */
    static final class FakeGemini implements GeminiClient.Transport {
        final Deque<Response> replies = new ArrayDeque<>();
        final List<JsonObject> requests = new ArrayList<>();
        final List<URI> uris = new ArrayList<>();
        final List<Map<String, String>> headers = new ArrayList<>();

        FakeGemini reply(int status, String body) {
            replies.add(new Response(status, body));
            return this;
        }

        @Override
        public Response post(URI uri, Map<String, String> requestHeaders, String body) {
            uris.add(uri);
            headers.add(requestHeaders);
            requests.add(JsonParser.parseString(body).getAsJsonObject());
            return replies.isEmpty() ? new Response(200, callReply("calculate_tax", null)) : replies.poll();
        }
    }

    static String textReply(String text) {
        return "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"text\":\"" + text + "\"}]},"
                + "\"finishReason\":\"STOP\"}]}";
    }

    static String callReply(String name, String id) {
        return "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[{\"functionCall\":{\"name\":\"" + name
                + "\",\"args\":{}" + (id == null ? "" : ",\"id\":\"" + id + "\"") + "},"
                + "\"thoughtSignature\":\"sig-123\"}]}}]}";
    }

    public static void main(String[] args) throws Exception {
        IncomeProfile profile = IncomeProfile.salaryOnly(13_00_000).withAmount(IncomeField.DEDUCTION_80C, 50_000);
        TaxTools tools = new TaxTools(() -> profile);

        // ---- A tool call, then an answer ----
        FakeGemini fake = new FakeGemini().reply(200, callReply("calculate_tax", "c1")).reply(200, textReply("You pay less in the new regime."));
        TaxAgent agent = new TaxAgent(new GeminiClient("test-key", "test-model", fake), tools);
        String answer = agent.ask("Which regime is better?");
        check("returns the final text", answer.equals("You pay less in the new regime."), answer);
        check("two requests were made", fake.requests.size() == 2, "" + fake.requests.size());
        check("API key sent as a header, not in the URL",
                "test-key".equals(fake.headers.get(0).get("x-goog-api-key")) && !fake.uris.get(0).toString().contains("test-key"),
                fake.uris.get(0).toString());
        check("calls generateContent for the configured model",
                fake.uris.get(0).toString().endsWith("/models/test-model:generateContent"), fake.uris.get(0).toString());

        JsonObject first = fake.requests.get(0);
        check("sends the system instruction", first.getAsJsonObject("systemInstruction").toString().contains("FY 2026-27"), "");
        check("declares the tools", first.getAsJsonArray("tools").get(0).getAsJsonObject()
                .getAsJsonArray("functionDeclarations").size() == 5, first.getAsJsonArray("tools").toString());

        JsonArray contents = fake.requests.get(1).getAsJsonArray("contents");
        JsonObject modelTurn = JsonParser.parseString(callReply("calculate_tax", "c1")).getAsJsonObject()
                .getAsJsonArray("candidates").get(0).getAsJsonObject().getAsJsonObject("content");
        check("model turn sent back unchanged, thought signature included", contents.get(1).equals(modelTurn),
                contents.get(1).toString());
        JsonObject functionResponse = contents.get(2).getAsJsonObject().getAsJsonArray("parts").get(0)
                .getAsJsonObject().getAsJsonObject("functionResponse");
        check("function result returned with the call's name and id",
                contents.get(2).getAsJsonObject().get("role").getAsString().equals("user")
                        && functionResponse.get("name").getAsString().equals("calculate_tax")
                        && functionResponse.get("id").getAsString().equals("c1"), functionResponse.toString());
        check("function result holds the Java tax figures", functionResponse.getAsJsonObject("response")
                .getAsJsonObject("new_regime").get("total_tax").getAsDouble() == 26_000, functionResponse.toString());

        // ---- Follow-up keeps the conversation ----
        fake.reply(200, textReply("Sure."));
        agent.ask("Thanks");
        check("follow-up sends the earlier turns", fake.requests.get(2).getAsJsonArray("contents").size() == 5,
                "" + fake.requests.get(2).getAsJsonArray("contents").size());
        agent.reset();
        fake.reply(200, textReply("Hi."));
        agent.ask("Hello");
        check("new chat starts empty", fake.requests.get(3).getAsJsonArray("contents").size() == 1, "");

        // ---- Step limit, and the failed turn is dropped from the history ----
        FakeGemini looping = new FakeGemini();
        TaxAgent stuck = new TaxAgent(new GeminiClient("k", "m", looping), tools);
        String error = expectFailure(() -> stuck.ask("Loop forever"));
        check("gives up after the step limit", looping.requests.size() == TaxAgent.MAX_STEPS && error.contains("too many steps"),
                looping.requests.size() + " " + error);
        looping.reply(200, textReply("ok"));
        stuck.ask("Fresh question");
        check("failed turn removed from history",
                looping.requests.get(looping.requests.size() - 1).getAsJsonArray("contents").size() == 1, "");

        // ---- Readable errors ----
        check("401 mentions the API key", errorFor(401, "{\"error\":{\"message\":\"API key not valid\"}}").contains("API key"), "");
        check("429 mentions the limit", errorFor(429, "{}").contains("limit"), "");
        check("404 mentions the model", errorFor(404, "{}").contains("test-model"), "");
        check("blocked prompt is explained", errorFor(200, "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}")
                .contains("SAFETY"), "");

        // ---- Tools ----
        JsonObject whatIf = new JsonObject();
        JsonArray changes = new JsonArray();
        JsonObject change = new JsonObject();
        change.addProperty("field", "deduction_80c");
        change.addProperty("amount", 1_50_000);
        changes.add(change);
        whatIf.add("changes", changes);
        JsonObject result = tools.call("what_if", whatIf);
        check("what_if lowers old-regime tax when 80C rises",
                result.getAsJsonObject("old_regime").get("saving").getAsDouble() > 0, result.toString());
        check("what_if leaves new-regime tax alone for 80C",
                result.getAsJsonObject("new_regime").get("saving").getAsDouble() == 0, result.toString());
        check("suggest_itr_form gives a form and the provisional note",
                tools.call("suggest_itr_form", new JsonObject()).get("form").getAsString().equals("ITR-1")
                        && tools.call("suggest_itr_form", new JsonObject()).has("note"), "");
        JsonObject explain = new JsonObject();
        explain.addProperty("field", "80C investments");
        check("explain_field finds a field by its label",
                tools.call("explain_field", explain).get("help").getAsString().contains("PPF"), "");
        check("get_income_profile never includes a name",
                !tools.call("get_income_profile", new JsonObject()).toString().toLowerCase().contains("\"name\""), "");
        check("unknown tool returns an error", tools.call("nope", new JsonObject()).has("error"), "");

        System.out.println(failed == 0 ? "all agent checks passed" : failed + " agent check(s) failed");
        if (failed > 0) System.exit(1);
    }

    interface Failing {
        void run() throws Exception;
    }

    static String expectFailure(Failing action) {
        try {
            action.run();
            return "(no error)";
        } catch (GeminiException e) {
            return e.getMessage();
        } catch (Exception e) {
            return "unexpected " + e;
        }
    }

    static String errorFor(int status, String body) {
        FakeGemini fake = new FakeGemini().reply(status, body);
        TaxAgent agent = new TaxAgent(new GeminiClient("k", "test-model", fake), new TaxTools(IncomeProfile::empty));
        return expectFailure(() -> agent.ask("hi"));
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
