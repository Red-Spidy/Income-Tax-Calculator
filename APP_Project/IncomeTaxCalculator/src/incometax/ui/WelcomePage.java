package incometax.ui;

import incometax.tax.Regime;

import javax.swing.*;
import java.awt.*;
import java.net.URL;

public class WelcomePage extends JFrame {
    JButton newRegimeButton, oldRegimeButton;

    public WelcomePage() {
        // Frame setup
        setTitle("Welcome to the Income Tax Calculator");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(500, 400);
        setLayout(new BorderLayout());

        // Welcome label
        JLabel welcomeLabel = new JLabel("Welcome to the Income Tax Calculator", SwingConstants.CENTER);
        welcomeLabel.setFont(new Font("Arial", Font.BOLD, 18));
        add(welcomeLabel, BorderLayout.NORTH);

        // Image panel: images.png is loaded from the classpath (the resources folder)
        JPanel imagePanel = new JPanel(new GridBagLayout());
        URL imageUrl = WelcomePage.class.getResource("/images.png");
        if (imageUrl != null) {
            imagePanel.add(new JLabel(new ImageIcon(imageUrl)));
        }
        add(imagePanel, BorderLayout.CENTER);

        // Button panel
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // New Regime Button
        newRegimeButton = new JButton("New Regime Calculator");
        newRegimeButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonPanel.add(newRegimeButton);

        // Old Regime Button
        oldRegimeButton = new JButton("Old Regime Calculator");
        oldRegimeButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        buttonPanel.add(oldRegimeButton);

        add(buttonPanel, BorderLayout.SOUTH);

        // Action listeners for regime selection
        newRegimeButton.addActionListener(e -> openIncomeTaxCalculator(Regime.NEW));
        oldRegimeButton.addActionListener(e -> openIncomeTaxCalculator(Regime.OLD));
    }

    private void openIncomeTaxCalculator(Regime regime) {
        new IncomeTaxCalculator(regime).setVisible(true);
        dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new WelcomePage().setVisible(true);
        });
    }
}
