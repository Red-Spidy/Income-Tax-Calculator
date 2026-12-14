package incometax.ui;

import incometax.tax.TaxCalculator;

import javax.swing.*;
import java.awt.*;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** The app's only window: a top bar with navigation and the Home, Calculator and Records screens. */
public final class MainFrame extends JFrame {
    private static final String HOME = "Home";
    private static final String CALCULATOR = "Calculator";
    private static final String RECORDS = "Records";
    private static final String INCOME = "Income & ITR";

    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final RecordsPanel recordsPanel = new RecordsPanel();
    private final Map<String, JToggleButton> navButtons = new HashMap<>();

    public MainFrame() {
        super("Income Tax Calculator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        screens.add(homeScreen(), HOME);
        screens.add(new CalculatorPanel(), CALCULATOR);
        screens.add(recordsPanel, RECORDS);
        screens.add(new IncomePanel(), INCOME);
        add(topBar(), BorderLayout.NORTH);
        add(screens, BorderLayout.CENTER);
        setSize(1180, 780);
        setMinimumSize(new Dimension(960, 640));
        setLocationRelativeTo(null);
        showScreen(HOME);
    }

    private JComponent topBar() {
        JLabel appName = Ui.heading("Income Tax Calculator", 16f);
        appName.setForeground(Color.WHITE);

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        nav.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (String screen : new String[]{HOME, CALCULATOR, INCOME, RECORDS}) {
            JToggleButton button = new JToggleButton(screen);
            button.addActionListener(e -> showScreen(screen));
            group.add(button);
            nav.add(button);
            navButtons.put(screen, button);
        }

        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Ui.ACCENT);
        bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        bar.add(appName, BorderLayout.WEST);
        bar.add(nav, BorderLayout.EAST);
        return bar;
    }

    private JComponent homeScreen() {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        URL logo = MainFrame.class.getResource("/images.png");
        if (logo != null) column.add(new JLabel(new ImageIcon(logo)));
        column.add(Box.createVerticalStrut(Ui.GAP));
        column.add(Ui.heading("Income Tax Calculator", 26f));
        column.add(Box.createVerticalStrut(6));
        column.add(new JLabel("Compare the old and new regimes for " + TaxCalculator.FINANCIAL_YEAR
                + ", work out tax on all your incomes and find your ITR form."));
        column.add(Box.createVerticalStrut(20));

        JButton calculate = new JButton("Calculate tax");
        JButton records = new JButton("View records");
        JButton income = new JButton("Income & ITR");
        calculate.addActionListener(e -> showScreen(CALCULATOR));
        records.addActionListener(e -> showScreen(RECORDS));
        income.addActionListener(e -> showScreen(INCOME));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, Ui.GAP, 0));
        for (JButton b : new JButton[]{calculate, income, records}) {
            b.setFont(b.getFont().deriveFont(Font.BOLD, 15f));
            b.setMargin(new Insets(8, 20, 8, 20));
            buttons.add(b);
        }
        column.add(buttons);

        for (Component c : column.getComponents()) ((JComponent) c).setAlignmentX(CENTER_ALIGNMENT);
        JPanel home = new JPanel(new GridBagLayout()); // centres the column
        home.add(column);
        return home;
    }

    private void showScreen(String screen) {
        if (RECORDS.equals(screen)) recordsPanel.reload();
        cards.show(screens, screen);
        navButtons.get(screen).setSelected(true);
    }

    /** Nimbus with a calmer accent and a slightly larger default font; falls back to the default look. */
    static void useNimbus() {
        UIManager.put("nimbusBase", new Color(0x3A5F85));
        UIManager.put("nimbusFocus", Ui.ACCENT);
        UIManager.put("nimbusSelectionBackground", Ui.ACCENT);
        UIManager.put("control", new Color(0xF3F5F8));
        for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
            if ("Nimbus".equals(info.getName())) {
                try {
                    UIManager.setLookAndFeel(info.getClassName());
                    UIManager.getLookAndFeelDefaults().put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14));
                } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
                    System.err.println("Nimbus not available, using the default look: " + e.getMessage());
                }
                return;
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            useNimbus();
            new MainFrame().setVisible(true);
        });
    }
}
