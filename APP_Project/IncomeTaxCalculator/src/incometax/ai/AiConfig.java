package incometax.ai;

import incometax.config.Settings;

/** Gemini settings: GEMINI_API_KEY and GEMINI_MODEL from the .env file. */
public final class AiConfig {
    /** A stable Flash model; Google retires model names often, so GEMINI_MODEL can override it. */
    public static final String DEFAULT_MODEL = "gemini-3.8-flash";

    private AiConfig() {
    }

    /** The API key, or null when none is set. */
    public static String apiKey() {
        return Settings.get("GEMINI_API_KEY");
    }

    public static String model() {
        String model = Settings.get("GEMINI_MODEL");
        return model == null ? DEFAULT_MODEL : model;
    }

    public static boolean isConfigured() {
        return apiKey() != null;
    }
}
