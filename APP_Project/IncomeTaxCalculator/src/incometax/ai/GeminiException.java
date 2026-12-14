package incometax.ai;

/** A Gemini request that failed, with a message that can be shown to the user as is. */
public class GeminiException extends Exception {
    public GeminiException(String message) {
        super(message);
    }
}
