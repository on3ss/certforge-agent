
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

        JPanel root = new JPanel(new BorderLayout(16, 20));
        root.setBorder(new EmptyBorder(24, 24, 20, 24));

        // Header
        JLabel title = new JLabel("Authenticate token");
        title.setFont(FontManager.semiBold(18f));

        JLabel description = new JLabel(
                "Enter your security token PIN to continue."
        );
        description.setFont(FontManager.regular(13f));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setAlignmentX(Component.LEFT_ALIGNMENT);

        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(description);

        // PIN input
        JLabel pinLabel = new JLabel("Token PIN");
        pinLabel.setFont(FontManager.medium(13f));

        pinField.setFont(FontManager.regular(14f));
        pinField.setColumns(22);

        JPanel form = new JPanel(new BorderLayout(0, 8));
        form.add(pinLabel, BorderLayout.NORTH);
        form.add(pinField, BorderLayout.CENTER);

        // Actions
        JButton cancel = new JButton("Cancel");
        cancel.setFont(FontManager.medium(13f));

        JButton authenticate = new JButton("Authenticate");
        authenticate.setFont(FontManager.semiBold(13f));

        authenticate.putClientProperty(
                "JButton.buttonType", "default"
        );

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

        if (dialog.result == null) {
            throw new IllegalStateException(
                    "PIN entry cancelled"
            );
        }

        return dialog.result;
    }
}
