package incometax.ai;

import incometax.config.Settings;

/**
 * Gemini settings, read from {@code ai.properties} on the classpath (copy
 * {@code resources/ai.properties.example} to {@code resources/ai.properties}).
 * Environment variables GEMINI_API_KEY and GEMINI_MODEL override the file.
 */
public final class AiConfig {
    /** A stable Flash model; Google retires model names often, so this can be changed in ai.properties. */
    public static final String DEFAULT_MODEL = "gemini-3.8-flash";
    private static final Settings SETTINGS = Settings.load("/ai.properties");

    private AiConfig() {
    }

    /** The API key, or null when none is set. */
    public static String apiKey() {
        return SETTINGS.get("GEMINI_API_KEY", "gemini.apiKey");
    }

    public static String model() {
        String model = SETTINGS.get("GEMINI_MODEL", "gemini.model");
        return model == null ? DEFAULT_MODEL : model;
    }

    public static boolean isConfigured() {
        return apiKey() != null;
    }
}
