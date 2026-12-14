package dev.certforge.agent.ui.swing;

import dev.certforge.agent.token.TokenCertificate;

import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

public final class CertificateRenderer extends RoundedPanel
        implements ListCellRenderer<TokenCertificate> {

    private static final int CORNER_RADIUS = 12;
    private static final int EXPIRING_SOON_DAYS = 30;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final JLabel nameLabel = new JLabel();
    private final JLabel statusLabel = new JLabel();
    private final JLabel tokenLabel = new JLabel();
    private final JLabel issuerLabel = new JLabel();
    private final JLabel expiryLabel = new JLabel();

    public CertificateRenderer() {
        super(new BorderLayout(12, 14), CORNER_RADIUS);

        setOpaque(false);
        setBorder(new EmptyBorder(12, 12, 12, 12));

        configureLabels();
        buildLayout();
    }

    private void configureLabels() {
        nameLabel.setFont(FontManager.semiBold(14f));
        statusLabel.setFont(FontManager.medium(12f));

        tokenLabel.setFont(FontManager.regular(12f));
        issuerLabel.setFont(FontManager.regular(12f));
        expiryLabel.setFont(FontManager.regular(12f));
    }

    private void buildLayout() {
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);

        header.add(nameLabel, BorderLayout.CENTER);
        header.add(statusLabel, BorderLayout.EAST);

        JPanel details = new JPanel();
        details.setOpaque(false);
        details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));

        details.add(tokenLabel);
        details.add(Box.createVerticalStrut(6));
        details.add(issuerLabel);
        details.add(Box.createVerticalStrut(6));
        details.add(expiryLabel);

        add(header, BorderLayout.NORTH);
        add(details, BorderLayout.CENTER);
    }

    @Override
    public Component getListCellRendererComponent(
            JList<? extends TokenCertificate> list,
            TokenCertificate value,
            int index,
            boolean isSelected,
            boolean cellHasFocus
    ) {
        X509Certificate certificate = value.certificate();

        boolean valid = isCurrentlyValid(certificate);
        boolean expiringSoon = isExpiringSoon(certificate);

        nameLabel.setText(commonName(certificate.getSubjectX500Principal().getName()));

        tokenLabel.setText("USB token: " + value.tokenLabel());

        issuerLabel.setText(
                "Issued by: " +
                        commonName(certificate.getIssuerX500Principal().getName())
        );

        expiryLabel.setText(
                "Valid until: " + formatDate(certificate.getNotAfter())
        );

        statusLabel.setText(getStatusText(valid, expiringSoon));
        statusLabel.setForeground(getStatusColor(valid, expiringSoon));

        Color background = isSelected
                ? list.getSelectionBackground()
                : list.getBackground();

        Color foreground = isSelected
                ? list.getSelectionForeground()
                : list.getForeground();

        setBackground(background);

        nameLabel.setForeground(foreground);

        Color detailForeground = isSelected
                ? foreground
                : UIManager.getColor("Label.disabledForeground");

        if (detailForeground == null) {
            detailForeground = foreground;
        }

        tokenLabel.setForeground(detailForeground);
        issuerLabel.setForeground(detailForeground);
        expiryLabel.setForeground(detailForeground);

        Color borderColor = isSelected
                ? UIManager.getColor("Component.focusColor")
                : UIManager.getColor("Component.borderColor");

        if (borderColor == null) {
            borderColor = foreground;
        }

        setBorder(BorderFactory.createCompoundBorder(
                new FlatRoundedBorder(borderColor, CORNER_RADIUS),
                new EmptyBorder(12, 12, 12, 12)
        ));

        return this;
    }

    private boolean isCurrentlyValid(X509Certificate certificate) {
        try {
            certificate.checkValidity();
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private boolean isExpiringSoon(X509Certificate certificate) {
        if (!isCurrentlyValid(certificate)) {
            return false;
        }

        LocalDate expiryDate = certificate.getNotAfter()
                .toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        LocalDate today = LocalDate.now();

        long daysUntilExpiry = today.until(expiryDate).getDays();

        return daysUntilExpiry >= 0
                && daysUntilExpiry <= EXPIRING_SOON_DAYS;
    }

    private String getStatusText(
            boolean valid,
            boolean expiringSoon
    ) {
        if (!valid) {
            return "Invalid";
        }

        if (expiringSoon) {
            return "Expires soon";
        }

        return "Valid";
    }

    private Color getStatusColor(
            boolean valid,
            boolean expiringSoon
    ) {
        if (!valid) {
            Color color = UIManager.getColor("Actions.Red");
            return color != null ? color : new Color(210, 70, 70);
        }

        if (expiringSoon) {
            Color color = UIManager.getColor("Actions.Yellow");
            return color != null ? color : new Color(190, 140, 30);
        }

        Color color = UIManager.getColor("Actions.Green");
        return color != null ? color : new Color(45, 150, 90);
    }

    private String formatDate(Date date) {
        return date.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(DATE_FORMAT);
    }

    public static String commonName(String distinguishedName) {
        if (distinguishedName == null || distinguishedName.isBlank()) {
            return "Unknown";
        }

        try {
            LdapName ldapName = new LdapName(distinguishedName);

            for (Rdn rdn : ldapName.getRdns()) {
                if ("CN".equalsIgnoreCase(rdn.getType())) {
                    return String.valueOf(rdn.getValue());
                }
            }
        } catch (Exception ignored) {
            // Fall through to the original distinguished name.
        }

        return distinguishedName;
    }
}