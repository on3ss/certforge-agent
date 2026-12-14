
package dev.certforge.agent.ui.swing;

import dev.certforge.agent.token.TokenCertificate;

import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class CertificateRenderer
        extends JPanel implements ListCellRenderer<TokenCertificate> {

    private final JLabel name = new JLabel();
    private final JLabel status = new JLabel();
    private final JLabel token = new JLabel();
    private final JLabel issuer = new JLabel();
    private final JLabel expiry = new JLabel();

    private final DateTimeFormatter dateFormat =
            DateTimeFormatter.ofPattern("dd MMM yyyy")
                    .withZone(ZoneId.systemDefault());

    public CertificateRenderer() {
        setLayout(new BorderLayout(12, 14));
        setBorder(new EmptyBorder(18, 18, 18, 18));

        name.setFont(FontManager.semiBold(15f));
        status.setFont(FontManager.medium(12f));

        token.setFont(FontManager.regular(13f));
        issuer.setFont(FontManager.regular(13f));
        expiry.setFont(FontManager.regular(13f));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);

        header.add(name, BorderLayout.CENTER);
        header.add(status, BorderLayout.EAST);

        JPanel details = new JPanel(
                new GridLayout(0, 1, 0, 9)
        );
        details.setOpaque(false);

        details.add(token);
        details.add(issuer);
        details.add(expiry);

        add(header, BorderLayout.NORTH);
        add(details, BorderLayout.CENTER);
    }

    @Override
    public Component getListCellRendererComponent(
            JList<? extends TokenCertificate> list,
            TokenCertificate value,
            int index,
            boolean selected,
            boolean focused
    ) {
        X509Certificate certificate = value.certificate();

        String commonName = commonName(
                certificate.getSubjectX500Principal().getName()
        );

        String issuerName = commonName(
                certificate.getIssuerX500Principal().getName()
        );

        Instant now = Instant.now();
        Instant notBefore = certificate.getNotBefore().toInstant();
        Instant notAfter = certificate.getNotAfter().toInstant();

        boolean expired = now.isAfter(notAfter);
        boolean notYetValid = now.isBefore(notBefore);
        boolean expiringSoon = !expired && !notYetValid
                && notAfter.isBefore(now.plusSeconds(30L * 86400));

        String validity;
        Color statusColor;

        if (expired) {
            validity = "Expired";
            statusColor = new Color(220, 65, 65);
        } else if (notYetValid) {
            validity = "Not yet valid";
            statusColor = new Color(210, 140, 35);
        } else if (expiringSoon) {
            validity = "Expires soon";
            statusColor = new Color(210, 140, 35);
        } else {
            validity = "Valid";
            statusColor = new Color(40, 160, 100);
        }

        name.setText(commonName);

        status.setText("  " + validity + "  ");
        status.setForeground(selected
                ? list.getSelectionForeground()
                : statusColor);

        token.setText("USB token: " + value.tokenLabel());
        issuer.setText("Issued by: " + issuerName);
        expiry.setText("Valid until: "
                + dateFormat.format(notAfter));

        Color foreground = selected
                ? list.getSelectionForeground()
                : list.getForeground();

        Color background = selected
                ? list.getSelectionBackground()
                : list.getBackground();

        setBackground(background);

        name.setForeground(foreground);
        token.setForeground(foreground);
        issuer.setForeground(foreground);
        expiry.setForeground(foreground);

        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(
                        selected
                                ? UIManager.getColor("Component.focusColor")
                                : UIManager.getColor("Component.borderColor")
                ),
                new EmptyBorder(17, 17, 17, 17)
        ));

        setToolTipText(
                "Token serial: " + value.tokenSerial()
        );

        return this;
    }

    private String commonName(String distinguishedName) {
        try {
            LdapName name = new LdapName(distinguishedName);

            for (Rdn rdn : name.getRdns()) {
                if ("CN".equalsIgnoreCase(rdn.getType())) {
                    return String.valueOf(rdn.getValue());
                }
            }
        } catch (Exception ignored) {
        }

        return "Unknown identity";
    }
}
