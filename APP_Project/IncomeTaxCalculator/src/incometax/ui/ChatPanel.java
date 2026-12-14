package incometax.ui;

import incometax.ai.AiConfig;
import incometax.ai.GeminiClient;
import incometax.ai.GeminiException;
import incometax.ai.TaxAgent;
import incometax.ai.TaxTools;
import incometax.tax.IncomeProfile;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/** Chat with the Gemini tax assistant, which can read the Income & ITR form through its tools. */
final class ChatPanel extends JPanel {
    private static final String SUGGEST_PROMPT = """
            Look at my incomes and deductions and use the tools to:
            1. Compare both regimes and tell me which one to choose.
            2. Suggest the 3 to 5 best legal ways for me to save tax this year that fit my situation, \
            with the rupee saving for each worked out with what_if.
            3. Tell me which ITR form to file and why.""";

    private record Message(String role, String text) {
    }

    private final Supplier<IncomeProfile> profile;
    private final List<Message> messages = new ArrayList<>();
    private final JEditorPane transcript = new JEditorPane("text/html", "");
    private final JTextField input = new JTextField();
    private final JButton send = new JButton("Send");
    private final JButton suggest = new JButton("Suggest tax savings");
    private final JButton newChat = new JButton("New chat");
    private TaxAgent agent;
    private boolean busy;

    /** @param profile returns the latest valid profile from the form; must be safe to call from any thread */
    ChatPanel(Supplier<IncomeProfile> profile) {
        super(new BorderLayout(0, 8));
        this.profile = profile;
        Ui.padded(this, 12);

        JLabel title = Ui.heading("Tax assistant", 16f);
        // A fixed wrap width lets Swing work out the label's height before the first layout.
        JLabel notice = new JLabel("<html><div style='width:300px'>Ask anything about these fields or your tax. "
                + "Your questions and the amounts you entered are sent to Google Gemini; your name is not.</div></html>");
        notice.setFont(notice.getFont().deriveFont(12f));
        notice.setForeground(Color.DARK_GRAY);
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.add(title, BorderLayout.NORTH);
        header.add(notice, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        transcript.setEditable(false);
        transcript.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        add(new JScrollPane(transcript), BorderLayout.CENTER);

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));
        inputRow.add(input, BorderLayout.CENTER);
        inputRow.add(send, BorderLayout.EAST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(suggest);
        buttons.add(Box.createHorizontalStrut(6));
        buttons.add(newChat);
        JPanel footer = new JPanel(new BorderLayout(0, 6));
        footer.add(inputRow, BorderLayout.NORTH);
        footer.add(buttons, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        send.addActionListener(e -> askTyped());
        input.addActionListener(e -> askTyped());
        suggest.addActionListener(e -> ask("Suggest ways to save tax and tell me which ITR to file.", SUGGEST_PROMPT));
        newChat.addActionListener(e -> startNewChat());

        if (AiConfig.isConfigured()) {
            messages.add(new Message("assistant", "Hi! Fill in your incomes on the left, then press **Suggest tax "
                    + "savings**, or ask me about any field, e.g. *What goes in 80C investments?*"));
        } else {
            messages.add(new Message("error", "The assistant needs a Gemini API key. Copy "
                    + "`resources/ai.properties.example` to `resources/ai.properties`, put your key in "
                    + "`gemini.apiKey`, and restart the app (or set the GEMINI_API_KEY environment variable). "
                    + "Everything else on this page works without it."));
            for (JComponent c : new JComponent[]{input, send, suggest, newChat}) c.setEnabled(false);
        }
        render();
    }

    private void askTyped() {
        String question = input.getText().trim();
        if (question.isEmpty() || busy) return;
        input.setText("");
        ask(question, question);
    }

    /** Shows {@code shown} as the user's message and sends {@code prompt} to the agent in the background. */
    private void ask(String shown, String prompt) {
        if (busy) return;
        if (agent == null) {
            agent = new TaxAgent(new GeminiClient(AiConfig.apiKey(), AiConfig.model()), new TaxTools(profile));
        }
        messages.add(new Message("user", shown));
        messages.add(new Message("thinking", "Thinking…"));
        setBusy(true);
        render();

        TaxAgent current = agent;
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws GeminiException {
                return current.ask(prompt);
            }

            @Override
            protected void done() {
                messages.removeIf(m -> m.role().equals("thinking"));
                try {
                    messages.add(new Message("assistant", get()));
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    messages.add(new Message("error", cause instanceof GeminiException
                            ? cause.getMessage() : "Something went wrong: " + cause));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                setBusy(false);
                render();
                input.requestFocusInWindow();
            }
        }.execute();
    }

    private void startNewChat() {
        if (busy) return;
        if (agent != null) agent.reset();
        messages.clear();
        messages.add(new Message("assistant", "New chat started. What would you like to know?"));
        render();
    }

    private void setBusy(boolean value) {
        busy = value;
        for (JComponent c : new JComponent[]{input, send, suggest, newChat}) c.setEnabled(!value);
    }

    private void render() {
        StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif; font-size:13pt'>");
        for (Message m : messages) {
            String style = switch (m.role()) {
                case "user" -> "background:#E3ECF6; margin:6px 0 6px 40px; padding:6px 9px";
                case "error" -> "background:#FBE9E7; color:#B3261E; margin:6px 40px 6px 0; padding:6px 9px";
                case "thinking" -> "color:#666666; margin:6px 0; padding:6px 9px";
                default -> "background:#FFFFFF; margin:6px 40px 6px 0; padding:6px 9px";
            };
            html.append("<div style='").append(style).append("'>").append(toHtml(m.text())).append("</div>");
        }
        transcript.setText(html.append("</body></html>").toString());
        SwingUtilities.invokeLater(() -> transcript.setCaretPosition(transcript.getDocument().getLength()));
    }

    /**
     * Turns the small amount of Markdown Gemini uses into simple HTML: **bold**, *italic*, `code`,
     * headings, and "-", "*" or "1." lists. Everything else is escaped.
     */
    static String toHtml(String markdown) {
        StringBuilder html = new StringBuilder();
        String openList = null;
        for (String rawLine : markdown.replace("\r", "").split("\n")) {
            String line = rawLine.strip();
            String listType = line.matches("[-*] .*") ? "ul" : line.matches("\\d+[.)] .*") ? "ol" : null;
            if (openList != null && !openList.equals(listType)) {
                html.append("</").append(openList).append('>');
                openList = null;
            }
            if (listType != null) {
                if (openList == null) html.append('<').append(listType).append('>');
                openList = listType;
                html.append("<li>").append(inline(line.replaceFirst("^([-*]|\\d+[.)]) ", ""))).append("</li>");
            } else if (line.startsWith("#")) {
                html.append("<b>").append(inline(line.replaceFirst("^#+\\s*", ""))).append("</b><br>");
            } else if (line.isEmpty()) {
                html.append("<br>");
            } else {
                html.append(inline(line)).append("<br>");
            }
        }
        if (openList != null) html.append("</").append(openList).append('>');
        String result = html.toString();
        while (result.endsWith("<br>")) result = result.substring(0, result.length() - 4);
        return result;
    }

    private static String inline(String text) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return escaped
                .replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>")
                .replaceAll("(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])", "<i>$1</i>")
                .replaceAll("`(.+?)`", "<code>$1</code>");
    }
}
