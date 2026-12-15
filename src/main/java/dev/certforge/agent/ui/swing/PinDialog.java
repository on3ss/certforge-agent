
package dev.certforge.agent.ui.swing;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class PinDialog extends JDialog {

    private final JPasswordField pinField =
            new JPasswordField(22);

    private char[] result;

    private PinDialog(Window owner) {
        super(
                owner,
                "CertForge - Token Authentication",
                ModalityType.APPLICATION_MODAL
        );

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(SwingDesignSystem.SPACE_4, SwingDesignSystem.SPACE_5));
        root.setBorder(new EmptyBorder(SwingDesignSystem.SPACE_5, SwingDesignSystem.SPACE_5,
                SwingDesignSystem.SPACE_4, SwingDesignSystem.SPACE_5));

        // Header
        JLabel title = SwingDesignSystem.title("Authenticate token");

        JLabel description = new JLabel(
                "Enter your security token PIN to continue."
        );
        description.setFont(FontManager.regular(SwingDesignSystem.FONT_BODY));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setAlignmentX(Component.LEFT_ALIGNMENT);

        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(description);

        // PIN input
        JLabel pinLabel = new JLabel("Token PIN");
        pinLabel.setFont(FontManager.medium(SwingDesignSystem.FONT_BODY));

        pinField.setFont(FontManager.regular(SwingDesignSystem.FONT_INPUT));
        pinField.setColumns(22);

        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.add(pinLabel, BorderLayout.NORTH);
        form.add(pinField, BorderLayout.CENTER);

        // Actions
        JButton cancel = SwingDesignSystem.secondaryButton("Cancel");

        JButton authenticate = SwingDesignSystem.primaryButton("Authenticate");

        cancel.addActionListener(e -> dispose());

        authenticate.addActionListener(e -> {
            result = pinField.getPassword();
            dispose();
        });

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );

        actions.add(cancel);
        actions.add(authenticate);

        // Layout
        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        setContentPane(root);

        getRootPane().setDefaultButton(authenticate);

        pack();
        setMinimumSize(new Dimension(400, getHeight()));
        setLocationRelativeTo(owner);

        SwingUtilities.invokeLater(
                pinField::requestFocusInWindow
        );
    }

    public static char[] show(Window owner) {
        PinDialog dialog = new PinDialog(owner);
        dialog.setVisible(true);

        return dialog.result;
    }
}
