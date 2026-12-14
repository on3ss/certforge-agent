package dev.certforge.agent.prompt;

import javax.swing.*;

public class SwingPrompt implements UserPrompt {
    public char[] pin() {
        JPasswordField field = new JPasswordField();

        int answer = JOptionPane.showConfirmDialog(
                null, field, "Enter token PIN", JOptionPane.OK_CANCEL_OPTION
        );

        if (answer != JOptionPane.OK_OPTION) {
            throw new IllegalStateException("PIN entry cancelled");
        }

        return field.getPassword();
    }

    public boolean confirm(String message) {
        int answer = JOptionPane.showConfirmDialog(
                null, message, "Confirm action", JOptionPane.OK_CANCEL_OPTION
        );

        return answer == JOptionPane.OK_OPTION;
    }
}
