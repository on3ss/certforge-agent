package dev.certforge.agent.ui.swing;

import dev.certforge.agent.SigningRequest;
import dev.certforge.agent.ui.UserPrompt;
import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

public class SwingPrompt implements UserPrompt {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy")
                    .withZone(ZoneId.systemDefault());

    private static final int DIALOG_WIDTH = 540;

    @Override
    public char[] pin() {
        return SwingUi.call(() -> PinDialog.show(null));
    }

    @Override
    public boolean confirm(TokenCertificate token, SigningRequest request) {
        return SwingUi.call(() -> showConfirmation(token, request));
    }

    private boolean showConfirmation(TokenCertificate token, SigningRequest request) {

        X509Certificate certificate = token.certificate();

        JDialog dialog = new JDialog(
                (Frame) null,
                "CertForge - Confirm Signing",
                true
        );

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        dialog.setResizable(false);

        // Header
        JLabel title = new JLabel("Review and sign");
        title.setFont(FontManager.semiBold(SwingDesignSystem.FONT_TITLE));
        String shortHash = HexFormat.of().formatHex(request.digest(), 0, 8);
        JLabel description = new JLabel("<html>"
                + escapeHtml(request.origin()) + " asks you to sign<br><b>"
                + escapeHtml(request.documentName()) + "</b><br>Digest: "
                + shortHash + "</html>");

//        JLabel description = new JLabel(
//                "Confirm that this is the identity you want to use."
//        );
        description.setFont(FontManager.regular(SwingDesignSystem.FONT_BODY));

        JPanel header = new JPanel(
                new BorderLayout(0, 7)
        );

        header.add(title, BorderLayout.NORTH);
        header.add(description, BorderLayout.CENTER);

        // Identity card
        JPanel identityCard = createIdentityCard(token);

        // Security information
        JLabel securityNote = new JLabel(
                "Your private signing key stays on your security token."
        );

        securityNote.setFont(FontManager.regular(SwingDesignSystem.FONT_LABEL));
        securityNote.setForeground(
                UIManager.getColor("Label.disabledForeground")
        );

        // Main content
        JPanel center = new JPanel(
                new BorderLayout(0, 12)
        );

        center.add(identityCard, BorderLayout.CENTER);
        center.add(securityNote, BorderLayout.SOUTH);

        // Actions
        JButton cancel = SwingDesignSystem.secondaryButton("Cancel");

        JButton sign = SwingDesignSystem.primaryButton("Sign");

        boolean certificateValid =
                isCertificateDateValid(certificate);

        sign.setEnabled(certificateValid);

        boolean[] approved = {false};

        cancel.addActionListener(e -> {
            dialog.dispose();
        });

        sign.addActionListener(e -> {
            approved[0] = true;
            dialog.dispose();
        });

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 8, 0)
        );

        actions.add(cancel);
        actions.add(sign);

        // Main layout
        JPanel root = new JPanel(
                new BorderLayout(0, 18)
        );

        root.setBorder(
                new EmptyBorder(22, 24, 20, 24)
        );

        root.setBackground(dialogBackground());

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);

        dialog.getRootPane().setDefaultButton(
                certificateValid ? sign : cancel
        );

        dialog.pack();

        dialog.setMinimumSize(
                new Dimension(DIALOG_WIDTH, dialog.getHeight())
        );

        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);

        return approved[0];
    }

    private JPanel createIdentityCard(TokenCertificate token) {

        X509Certificate certificate = token.certificate();

        JPanel card = new JPanel(
                new BorderLayout(0, 13)
        );

        card.setBackground(SwingDesignSystem.cardSurface());

        card.setBorder(SwingDesignSystem.cardBorder(SwingDesignSystem.SPACE_4));

        // Identity heading
        String subject = certificate
                .getSubjectX500Principal()
                .getName();

        JLabel name = new JLabel(
                CertificateRenderer.commonName(subject)
        );

        name.setFont(FontManager.semiBold(SwingDesignSystem.FONT_HEADING));

        JLabel subtitle = new JLabel(
                "Your digital signing identity"
        );

        subtitle.setFont(FontManager.regular(SwingDesignSystem.FONT_LABEL));
        subtitle.setForeground(
                UIManager.getColor("Label.disabledForeground")
        );

        JPanel identity = new JPanel(
                new BorderLayout(0, 3)
        );

        identity.setOpaque(false);

        identity.add(name, BorderLayout.NORTH);
        identity.add(subtitle, BorderLayout.CENTER);

        // Certificate validity
        JLabel status = new JLabel(
                getValidityStatus(certificate)
        );

        status.setFont(FontManager.medium(SwingDesignSystem.FONT_LABEL));
        status.setForeground(
                getValidityColor(certificate)
        );

        JPanel heading = new JPanel(
                new BorderLayout(8, 0)
        );

        heading.setOpaque(false);

        heading.add(identity, BorderLayout.CENTER);
        heading.add(status, BorderLayout.EAST);

        // Compact certificate details
        JPanel details = new JPanel(
                new GridBagLayout()
        );

        details.setOpaque(false);

        addDetail(
                details,
                0,
                "Security token",
                token.tokenLabel()
        );

        addDetail(
                details,
                1,
                "Issued by",
                CertificateRenderer.commonName(
                        certificate.getIssuerX500Principal().getName()
                )
        );

        addDetail(
                details,
                2,
                "Valid until",
                DATE_FORMAT.format(
                        certificate.getNotAfter().toInstant()
                )
        );

        card.add(heading, BorderLayout.NORTH);
        card.add(details, BorderLayout.CENTER);

        return card;
    }

    private void addDetail(
            JPanel panel,
            int row,
            String label,
            String value
    ) {
        GridBagConstraints gbc = new GridBagConstraints();

        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(5, 0, 5, 12);

        // Label
        gbc.gridx = 0;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;

        JLabel labelComponent = new JLabel(label);

        labelComponent.setFont(
                FontManager.regular(SwingDesignSystem.FONT_DETAIL)
        );

        labelComponent.setForeground(
                UIManager.getColor("Label.disabledForeground")
        );

        panel.add(labelComponent, gbc);

        // Value
        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 0, 5, 0);

        JLabel valueComponent = new JLabel(value);

        valueComponent.setFont(
                FontManager.medium(SwingDesignSystem.FONT_DETAIL)
        );

        panel.add(valueComponent, gbc);
    }

    private boolean isCertificateDateValid(
            X509Certificate certificate
    ) {
        try {
            certificate.checkValidity();
            return true;
        } catch (CertificateExpiredException
                 | CertificateNotYetValidException e) {
            return false;
        }
    }

    private String getValidityStatus(
            X509Certificate certificate
    ) {
        try {
            certificate.checkValidity();
            return "Valid";
        } catch (CertificateExpiredException e) {
            return "Expired";
        } catch (CertificateNotYetValidException e) {
            return "Not yet valid";
        }
    }

    private Color getValidityColor(
            X509Certificate certificate
    ) {
        Color color = UIManager.getColor(
                isCertificateDateValid(certificate)
                        ? "Actions.Green"
                        : "Actions.Red"
        );

        return color != null
                ? color
                : UIManager.getColor("Label.foreground");
    }

    private static Color dialogBackground() {
        Color base = UIManager.getColor("Panel.background");
        return base != null ? base : new Color(60, 63, 65);
    }

    @Override
    public boolean confirmFinalPinAttempt(TokenCertificate token) {
        return SwingUi.call(() -> showFinalPinAttempt(token));
    }

    private boolean showFinalPinAttempt(TokenCertificate token) {

        String tokenName = token.tokenLabel();

        String message = """
                <html>
                <div style='width: 340px;'>
                    <b>This is the final PIN attempt.</b>
                    <br><br>
                    Entering an incorrect PIN may permanently lock
                    the token until it is unlocked through the
                    token issuer's procedure.
                    <br><br>
                    Token: <b>%s</b>
                    <br><br>
                    Do you want to continue?
                </div>
                </html>
                """.formatted(
                escapeHtml(tokenName)
        );

        int result = JOptionPane.showConfirmDialog(
                null,
                message,
                "CertForge - Final PIN Attempt",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        return result == JOptionPane.YES_OPTION;
    }

    @Override
    public void showError(String message) {
        SwingUi.call(() -> {
            showErrorDialog(message);
            return null;
        });
    }

    private void showErrorDialog(String message) {

        JOptionPane.showMessageDialog(
                null,
                message,
                "CertForge - Authentication Error",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
