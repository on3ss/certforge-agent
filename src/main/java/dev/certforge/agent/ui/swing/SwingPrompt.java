
package dev.certforge.agent.ui.swing;

import dev.certforge.agent.prompt.UserPrompt;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class SwingPrompt implements UserPrompt {

    @Override
    public char[] pin() {
        return SwingUi.call(() -> PinDialog.show(null));
    }

    @Override
    public boolean confirm(String message) {
        return SwingUi.call(() -> showConfirmation(null, message));
    }

    private boolean showConfirmation(Window owner, String message) {

        JDialog dialog = new JDialog(
                owner,
                "CertForge - Confirm Signing",
                Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        // Main container
        JPanel root = new JPanel(new BorderLayout(0, 20));
        root.setBorder(new EmptyBorder(24, 24, 20, 24));

        // Header
        JLabel title = new JLabel("Confirm signing operation");
        title.setFont(FontManager.semiBold(17f));
        title.setHorizontalAlignment(SwingConstants.LEFT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Message
        JTextArea details = new JTextArea(message);
        details.setFont(FontManager.regular(13f));
        details.setEditable(false);
        details.setFocusable(false);
        details.setOpaque(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setBorder(null);
        details.setAlignmentX(Component.LEFT_ALIGNMENT);
        // Let the text area size itself from the message or give it a fixed preferred width:
        details.setPreferredSize(new Dimension(420, 60));

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setAlignmentX(Component.LEFT_ALIGNMENT);

        content.add(title);
        content.add(Box.createVerticalStrut(16));
        content.add(details);

        // Make sure the strut also uses LEFT_ALIGNMENT
        // (or simply use Box.createRigidArea and set its alignment)

        // Actions
        JButton cancel = new JButton("Cancel");
        cancel.setFont(FontManager.medium(13f));

        JButton confirm = new JButton("Sign");
        confirm.setFont(FontManager.semiBold(13f));
        confirm.putClientProperty("JButton.buttonType", "default");

        boolean[] approved = {false};

        cancel.addActionListener(e -> dialog.dispose());

        confirm.addActionListener(e -> {
            approved[0] = true;
            dialog.dispose();
        });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(cancel);
        actions.add(confirm);

        root.add(content, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(confirm);

        dialog.pack();
        dialog.setMinimumSize(new Dimension(440, dialog.getHeight()));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);

        return approved[0];
    }
}
