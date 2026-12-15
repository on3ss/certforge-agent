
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
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class CertificateRenderer
        extends RoundedPanel
        implements ListCellRenderer<TokenCertificate> {

    private static final int RADIUS = 12;
    private static final int CARD_GAP = 12;
    private static final int EXPIRING_SOON_DAYS = 30;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final JPanel wrapper = new JPanel(new BorderLayout());

    private final Avatar avatar = new Avatar();
    private final JLabel name = new JLabel();
    private final StatusPill status = new StatusPill();

    private final JLabel token = new JLabel();
    private final JLabel issuer = new JLabel();
    private final JLabel expiry = new JLabel();

    public CertificateRenderer() {
        super(new BorderLayout(0, 12), RADIUS);

        setOpaque(false);

        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(0, 0, CARD_GAP, 0));
        wrapper.add(this, BorderLayout.CENTER);

        buildLayout();
    }

    private void buildLayout() {
        // Header
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        name.setFont(FontManager.semiBold(15f));

        header.add(avatar, BorderLayout.WEST);
        header.add(name, BorderLayout.CENTER);
        header.add(status, BorderLayout.EAST);

        // Certificate details
        JPanel details = new JPanel(new GridLayout(3, 1, 0, 6));
        details.setOpaque(false);

        configureDetail(token);
        configureDetail(issuer);
        configureDetail(expiry);

        details.add(token);
        details.add(issuer);
        details.add(expiry);

        add(header, BorderLayout.NORTH);
        add(details, BorderLayout.CENTER);
    }

    private void configureDetail(JLabel label) {
        label.setFont(FontManager.regular(12f));
    }

    @Override
    public Component getListCellRendererComponent(
            JList<? extends TokenCertificate> list,
            TokenCertificate value,
            int index,
            boolean selected,
            boolean cellHasFocus
    ) {
        X509Certificate certificate = value.certificate();

        String commonName = commonName(
                certificate.getSubjectX500Principal().getName()
        );

        boolean valid = isValid(certificate);
        boolean expiringSoon = isExpiringSoon(certificate);

        Color foreground = color("Label.foreground", Color.WHITE);
        Color base = color("Panel.background", new Color(60, 63, 65));
        Color selection = color("Component.focusColor", new Color(59, 111, 196));

        // Each card owns its own background.
        Color background = selected
                ? selection
                : cardSurface(base);

        setBackground(background);

        // Name
        name.setText(commonName);
        name.setForeground(foreground);

        // Avatar
        avatar.setInitial(commonName, background, foreground);

        // Status
        status.setText(statusText(valid, expiringSoon));
        status.setColor(statusColor(valid, expiringSoon));

        // Details
        token.setText("USB token       " + value.tokenLabel());

        issuer.setText(
                "Issued by         " +
                        commonName(certificate.getIssuerX500Principal().getName())
        );

        expiry.setText(
                "Valid until       " +
                        DATE_FORMAT.format(
                                certificate.getNotAfter().toInstant()
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                        )
        );

        Color secondary = color(
                "Label.disabledForeground",
                foreground.darker()
        );

        token.setForeground(selected ? foreground : secondary);
        issuer.setForeground(selected ? foreground : secondary);
        expiry.setForeground(selected ? foreground : secondary);

        // Card border
        Color border = selected
                ? selection.brighter()
                : color("Component.borderColor", base.brighter());

        setBorder(BorderFactory.createCompoundBorder(
                new FlatRoundedBorder(border, RADIUS),
                new EmptyBorder(14, 16, 14, 16)
        ));

        return wrapper;
    }

    private boolean isValid(X509Certificate certificate) {
        try {
            certificate.checkValidity();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isExpiringSoon(X509Certificate certificate) {
        if (!isValid(certificate)) {
            return false;
        }

        LocalDate expiryDate = certificate.getNotAfter().toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDate();

        long days = ChronoUnit.DAYS.between(
                LocalDate.now(),
                expiryDate
        );

        return days >= 0 && days <= EXPIRING_SOON_DAYS;
    }

    private String statusText(boolean valid, boolean expiringSoon) {
        if (!valid) {
            return "Invalid";
        }

        if (expiringSoon) {
            return "Expires soon";
        }

        return "Valid";
    }

    private Color statusColor(boolean valid, boolean expiringSoon) {
        if (!valid) {
            return color("Actions.Red", new Color(210, 70, 70));
        }

        if (expiringSoon) {
            return color("Actions.Yellow", new Color(190, 140, 30));
        }

        return color("Actions.Green", new Color(45, 150, 90));
    }

    private static Color cardSurface(Color base) {
        return isDark(base)
                ? blend(base, Color.WHITE, 0.07f)
                : blend(base, Color.BLACK, 0.04f);
    }

    private static Color color(String key, Color fallback) {
        Color value = UIManager.getColor(key);
        return value != null ? value : fallback;
    }

    private static Color blend(Color base, Color overlay, float ratio) {
        float inverse = 1f - ratio;

        return new Color(
                Math.round(base.getRed() * inverse + overlay.getRed() * ratio),
                Math.round(base.getGreen() * inverse + overlay.getGreen() * ratio),
                Math.round(base.getBlue() * inverse + overlay.getBlue() * ratio)
        );
    }

    private static boolean isDark(Color color) {
        double luminance =
                0.299 * color.getRed()
                        + 0.587 * color.getGreen()
                        + 0.114 * color.getBlue();

        return luminance < 128;
    }

    public static String commonName(String distinguishedName) {
        if (distinguishedName == null || distinguishedName.isBlank()) {
            return "Unknown";
        }

        try {
            for (Rdn rdn : new LdapName(distinguishedName).getRdns()) {
                if ("CN".equalsIgnoreCase(rdn.getType())) {
                    return String.valueOf(rdn.getValue());
                }
            }
        } catch (Exception ignored) {
            // Return the original value if parsing fails.
        }

        return distinguishedName;
    }

    private static final class Avatar extends JComponent {

        private String initial = "?";
        private Color background = Color.GRAY;
        private Color foreground = Color.WHITE;

        Avatar() {
            Dimension size = new Dimension(36, 36);
            setPreferredSize(size);
            setMinimumSize(size);
            setMaximumSize(size);
            setOpaque(false);
        }

        void setInitial(
                String name,
                Color background,
                Color foreground
        ) {
            this.initial = name.isBlank()
                    ? "?"
                    : name.substring(0, 1).toUpperCase(Locale.ROOT);

            this.background = blend(background, Color.WHITE, 0.22f);
            this.foreground = foreground;

            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.setColor(background);
            g.fillOval(0, 0, getWidth(), getHeight());

            g.setColor(foreground);
            g.setFont(FontManager.semiBold(14f));

            FontMetrics fm = g.getFontMetrics();

            g.drawString(
                    initial,
                    (getWidth() - fm.stringWidth(initial)) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent()
            );

            g.dispose();
        }
    }

    private static final class StatusPill extends JComponent {

        private static final int PADDING_X = 10;
        private static final int PADDING_Y = 4;

        private String text = "";
        private Color color = Color.GREEN;

        StatusPill() {
            setOpaque(false);
        }

        void setText(String text) {
            this.text = text;
            revalidate();
            repaint();
        }

        void setColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            Font font = FontManager.medium(11f);
            FontMetrics fm = getFontMetrics(font);

            return new Dimension(
                    fm.stringWidth(text) + PADDING_X * 2,
                    Math.max(26, fm.getHeight() + PADDING_Y * 2)
            );
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            int width = getWidth();
            int height = getHeight();

            g.setColor(blend(getParentBackground(), color, 0.14f));
            g.fillRoundRect(0, 0, width - 1, height - 1, height, height);

            g.setColor(blend(getParentBackground(), color, 0.55f));
            g.drawRoundRect(0, 0, width - 1, height - 1, height, height);

            g.setColor(color);
            g.setFont(FontManager.medium(11f));

            FontMetrics fm = g.getFontMetrics();

            g.drawString(
                    text,
                    (width - fm.stringWidth(text)) / 2,
                    (height - fm.getHeight()) / 2 + fm.getAscent()
            );

            g.dispose();
        }

        private Color getParentBackground() {
            Container parent = getParent();

            while (parent != null) {
                if (parent instanceof RoundedPanel) {
                    return parent.getBackground();
                }

                parent = parent.getParent();
            }

            return color("Panel.background", new Color(60, 63, 65));
        }
    }
}
