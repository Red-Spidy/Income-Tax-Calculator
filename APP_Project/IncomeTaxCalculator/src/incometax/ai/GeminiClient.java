package incometax.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * Calls the Gemini generateContent REST endpoint. The API key goes in the x-goog-api-key header,
 * never in the URL.
 */
public class GeminiClient {
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    /** Sends one HTTP POST; tests replace it with a fake server. */
    public interface Transport {
        record Response(int status, String body) {
        }

        Response post(URI uri, Map<String, String> headers, String body) throws IOException, InterruptedException;
    }

    private final String apiKey;
    private final String model;
    private final Transport transport;

    public GeminiClient(String apiKey, String model) {
        this(apiKey, model, httpTransport());
    }

    GeminiClient(String apiKey, String model, Transport transport) {
        this.apiKey = apiKey;
        this.model = model;
        this.transport = transport;
    }

    /** Sends a generateContent request and returns the first candidate's content, exactly as received. */
    public JsonObject generate(JsonObject request) throws GeminiException {
        Transport.Response response;
        try {
            response = transport.post(URI.create(BASE_URL + model + ":generateContent"),
                    Map.of("x-goog-api-key", apiKey, "Content-Type", "application/json"), request.toString());
        } catch (IOException e) {
            throw new GeminiException("Could not reach Gemini. Check your internet connection. (" + e.getMessage() + ")");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GeminiException("The request to Gemini was interrupted.");
        }
        if (response.status() != 200) throw new GeminiException(describeError(response));

        JsonObject body;
        try {
            body = JsonParser.parseString(response.body()).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new GeminiException("Gemini sent a reply that could not be read.");
        }
        JsonArray candidates = body.has("candidates") ? body.getAsJsonArray("candidates") : new JsonArray();
        if (candidates.isEmpty()) {
            String reason = body.has("promptFeedback") && body.getAsJsonObject("promptFeedback").has("blockReason")
                    ? body.getAsJsonObject("promptFeedback").get("blockReason").getAsString() : "no answer";
            throw new GeminiException("Gemini did not answer this question (" + reason + "). Try rephrasing it.");
        }
        JsonObject candidate = candidates.get(0).getAsJsonObject();
        if (!candidate.has("content") || !candidate.getAsJsonObject("content").has("parts")) {
            String reason = candidate.has("finishReason") ? candidate.get("finishReason").getAsString() : "empty reply";
            throw new GeminiException("Gemini stopped without an answer (" + reason + "). Try rephrasing the question.");
        }
        return candidate.getAsJsonObject("content");
    }

    private String describeError(Transport.Response response) {
        String detail = errorMessage(response.body());
        return switch (response.status()) {
            case 400 -> "Gemini rejected the request" + detail;
            case 401, 403 -> "The Gemini API key was rejected. Check gemini.apiKey in resources/ai.properties" + detail;
            case 404 -> "Gemini model '" + model + "' was not found. Set gemini.model in resources/ai.properties "
                    + "to a current model" + detail;
            case 429 -> "Gemini usage limit reached. Wait a minute and try again" + detail;
            default -> response.status() >= 500
                    ? "Gemini is having problems right now (HTTP " + response.status() + "). Try again shortly."
                    : "Gemini request failed (HTTP " + response.status() + ")" + detail;
        };
    }

    /** The "error.message" from a Gemini error body, formatted as ": message.", or "." when there is none. */
    private static String errorMessage(String body) {
        try {
            JsonElement error = JsonParser.parseString(body).getAsJsonObject().get("error");
            if (error != null && error.getAsJsonObject().has("message")) {
                return ": " + error.getAsJsonObject().get("message").getAsString();
            }
        } catch (RuntimeException ignored) {
            // Not JSON; fall through to the plain message.
        }
        return ".";
    }

    private static Transport httpTransport() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        return (uri, headers, body) -> {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(60))
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            headers.forEach(request::header);
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Transport.Response(response.statusCode(), response.body());
        };
    }
}
