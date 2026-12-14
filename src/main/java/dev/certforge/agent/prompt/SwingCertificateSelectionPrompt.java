
package dev.certforge.agent.prompt;

import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Optional;

public class SwingCertificateSelectionPrompt
        implements CertificateSelectionPrompt {

    @Override
    public Optional<TokenCertificate> select(
            List<TokenCertificate> certificates
    ) {

        if (certificates == null || certificates.isEmpty()) {
            return Optional.empty();
        }

        JList<TokenCertificate> list =
                new JList<>(certificates.toArray(TokenCertificate[]::new));

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setVisibleRowCount(Math.min(certificates.size(), 8));
        list.setCellRenderer(new CertificateRenderer());

        if (!certificates.isEmpty()) {
            list.setSelectedIndex(0);
        }

        JScrollPane scrollPane = new JScrollPane(list);
        scrollPane.setPreferredSize(new Dimension(550, 250));

        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        panel.add(
                new JLabel("Select a certificate for signing:"),
                BorderLayout.NORTH
        );

        panel.add(scrollPane, BorderLayout.CENTER);

        int result = JOptionPane.showConfirmDialog(
                null,
                panel,
                "CertForge - Certificate Selection",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }

        return Optional.ofNullable(list.getSelectedValue());
    }

    private static class CertificateRenderer
            extends DefaultListCellRenderer {

        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {

            super.getListCellRendererComponent(
                    list, value, index, isSelected, cellHasFocus
            );

            TokenCertificate tokenCertificate = (TokenCertificate) value;
            X509Certificate certificate = tokenCertificate.certificate();

            String subject = certificate
                    .getSubjectX500Principal().getName();

            String issuer = certificate
                    .getIssuerX500Principal().getName();

            String validity =
                    certificate.getNotBefore() + " - " +
                            certificate.getNotAfter();

            setText("<html><b>" + escape(subject) + "</b><br/>" +
                    "Token: " + escape(tokenCertificate.tokenLabel()) +
                    " | Serial: " + escape(tokenCertificate.tokenSerial()) +
                    "<br/>Issuer: " + escape(issuer) +
                    "<br/>Valid: " + escape(validity) +
                    "</html>");

            setBorder(new EmptyBorder(8, 8, 8, 8));

            return this;
        }

        private String escape(String value) {
            if (value == null) {
                return "";
            }

            return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;");
        }
    }
}
